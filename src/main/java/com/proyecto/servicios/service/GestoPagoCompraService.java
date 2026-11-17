package com.proyecto.servicios.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.client.GestoPagoTransaccionClient;
import com.proyecto.servicios.config.security.SecurityHelper;
import com.proyecto.servicios.entity.banco.Cliente;
import com.proyecto.servicios.entity.banco.Cuenta;
import com.proyecto.servicios.entity.banco.EstatusCuenta;
import com.proyecto.servicios.entity.banco.Usuario;
import com.proyecto.servicios.entity.gestopago.GestoPagoProducto;
import com.proyecto.servicios.entity.gestopago.GestoPagoTransaccion;
import com.proyecto.servicios.exception.banco.AccesoDenegadoException;
import com.proyecto.servicios.exception.banco.CuentaNoEncontradaException;
import com.proyecto.servicios.exception.banco.ReglaNegocioException;
import com.proyecto.servicios.exception.banco.UsuarioInactivoException;
import com.proyecto.servicios.model.gestopago.CompraResponseDto;
import com.proyecto.servicios.model.gestopago.CompraServicioRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoTxRequest;
import com.proyecto.servicios.repositorys.banco.CuentaRepository;
import com.proyecto.servicios.repositorys.banco.UsuarioRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoProductoRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoTransaccionRepository;
import com.proyecto.servicios.service.banco.CuentaService;
import com.proyecto.servicios.util.AesEncryption;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
public class GestoPagoCompraService {

    private static final DateTimeFormatter HORA_LOCAL_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Autowired
    private SecurityHelper securityHelper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CuentaRepository cuentaRepository;

    @Autowired
    private CuentaService cuentaService;

    @Autowired
    private GestoPagoProductoRepository productoRepository;

    @Autowired
    private GestoPagoTokenService tokenService;

    @Autowired
    private GestoPagoTransaccionClient transaccionClient;

    @Autowired
    private GestoPagoTransaccionRepository transaccionRepository;

    @Autowired
    private PinAutorizacionService pinService;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${gestopago.crypto.key:HPo7OLqB4Fkk4E2yGOtwqw8H5fHR9kNx67OR4g4UdlA=}")
    private String aesKey;

    @Value("${gestopago.crypto.iv:p5ldmBPdd/9pjC0bDC/nSg==}")
    private String aesIv;

    @Value("${gestopago.auth.api-key:YSX1HpAFum4TpCecyFBxs4eIjAlbhKqK6fpcSQp8}")
    private String apiKey;

    @Value("${gestopago.tx.unidad-default:083}")
    private String unidadDefault;

    @Value("${gestopago.tx.mock-mode:false}")
    private boolean mockMode;

    @Transactional
    public CompraResponseDto procesarCompra(CompraServicioRequest request) {
        log.info("Iniciando flujo de compra para producto={} y servicio={}", request.getIdProducto(), request.getIdServicio());

        String correoAutenticado = securityHelper.obtenerCorreoAutenticado();
        if (correoAutenticado == null || correoAutenticado.isBlank()) {
            throw new AccesoDenegadoException("Se requiere una sesión activa con token JWT para realizar esta operación.");
        }

        Usuario usuario = usuarioRepository.findByCorreo(correoAutenticado)
                .orElseThrow(() -> new AccesoDenegadoException("Usuario en sesión no registrado en el sistema."));

        if (Boolean.FALSE.equals(usuario.getActivo())) {
            throw new UsuarioInactivoException("El usuario asociado a la sesión se encuentra inactivo.");
        }

        Cliente cliente = usuario.getCliente();
        if (cliente == null) {
            throw new ReglaNegocioException("El usuario autenticado no tiene un cliente financiero asociado.");
        }

        Cuenta cuenta;
        if (request.getNumeroCuenta() != null && !request.getNumeroCuenta().isBlank()) {
            String numSolicitado = request.getNumeroCuenta().trim();
            cuenta = cuentaRepository.findByNumeroCuenta(numSolicitado)
                    .orElseThrow(() -> new CuentaNoEncontradaException("Cuenta no encontrada con número: " + numSolicitado));

            if (!cuenta.getCliente().getId().equals(cliente.getId())) {
                log.warn("Usuario {} intentó operar sobre cuenta ajena {}", correoAutenticado, numSolicitado);
                throw new AccesoDenegadoException("La cuenta bancaria especificada no pertenece al usuario autenticado.");
            }
        } else {
            List<Cuenta> cuentas = cuentaRepository.findByClienteId(cliente.getId());
            cuenta = cuentas.stream()
                    .filter(c -> c.getEstatus() == EstatusCuenta.ACTIVA)
                    .findFirst()
                    .orElseThrow(() -> new ReglaNegocioException("El usuario no posee cuentas bancarias en estatus ACTIVA."));
        }

        if (cuenta.getEstatus() != EstatusCuenta.ACTIVA) {
            throw new ReglaNegocioException("La cuenta bancaria " + cuenta.getNumeroCuenta() +
                    " no está disponible para operaciones. Estatus actual: " + cuenta.getEstatus());
        }

        BigDecimal montoFinal = determinarMonto(request);

        if (cuenta.getSaldo().compareTo(montoFinal) < 0) {
            throw new ReglaNegocioException(String.format(
                    "Saldo insuficiente. La cuenta %s cuenta con $%.2f y el monto requerido es $%.2f.",
                    cuenta.getNumeroCuenta(), cuenta.getSaldo(), montoFinal));
        }

        pinService.validarPin(usuario.getCorreo(), request.getPin());

        String bearerToken = tokenService.obtenerBearerTokenValido();
        log.info("Token de autorización GestoPago verificado exitosamente.");

        String horaLocal = LocalDateTime.now().format(HORA_LOCAL_FORMATTER);
        String upc = (request.getUpc() != null && !request.getUpc().isBlank())
                ? request.getUpc().trim()
                : "UPC" + (System.currentTimeMillis() % 10000000000L);
        String unidad = (request.getUnidad() != null && !request.getUnidad().isBlank())
                ? request.getUnidad().trim()
                : unidadDefault;

        boolean esServicio = (request.getReferencia() != null && !request.getReferencia().trim().isBlank());
        String referenciaFinal = esServicio ? request.getReferencia().trim() : null;
        Double montoPagoFinal = esServicio ? montoFinal.doubleValue() : null;

        GestoPagoTxRequest txPayload = GestoPagoTxRequest.builder()
                .idProducto(request.getIdProducto())
                .idServicio(request.getIdServicio())
                .telefono(request.getTelefono().trim())
                .horaLocal(horaLocal)
                .referencia(referenciaFinal)
                .montoPago(montoPagoFinal)
                .upc(upc)
                .unidad(unidad)
                .build();

        String firmaAes;
        try {
            String jsonPayload = objectMapper.writeValueAsString(txPayload);
            firmaAes = AesEncryption.encrypt(jsonPayload, aesKey, aesIv);
            log.info("Firma AES generada correctamente para UPC={}", upc);
        } catch (Exception e) {
            log.error("Error al generar firma AES con algoritmo CBC/PKCS5Padding: {}", e.getMessage(), e);
            throw new ReglaNegocioException("Error de seguridad al generar el cifrado de la transacción: " + e.getMessage());
        }

        MultiValueMap<String, String> formParams = new LinkedMultiValueMap<>();
        formParams.add("random", String.valueOf(System.currentTimeMillis()));
        formParams.add("signed", firmaAes);

        String respuestaGestoPagoRaw = "";
        Object respuestaObj = null;
        try {
            if (mockMode) {
                log.info("[MOCK MODE ACTIVADO] Simulando respuesta exitosa de GestoPago sendTx");
                respuestaGestoPagoRaw = String.format("{\"codigo\":200,\"mensaje\":\"Transaccion exitosa simulada\",\"folio\":\"FOL-%s\"}", upc);
            } else {
                respuestaGestoPagoRaw = transaccionClient.sendTx(
                        "Bearer " + bearerToken,
                        (apiKey != null && !apiKey.isBlank()) ? apiKey.trim() : null,
                        formParams
                );
            }

            log.info("Respuesta cruda de GestoPago sendTx: {}", respuestaGestoPagoRaw);

            try {
                respuestaObj = objectMapper.readValue(respuestaGestoPagoRaw, Object.class);
            } catch (Exception ex) {
                respuestaObj = respuestaGestoPagoRaw;
            }

            validarRespuestaGestoPago(respuestaGestoPagoRaw);

        } catch (FeignException fe) {
            String detalleError = fe.contentUTF8();
            log.error("Error Feign al consumir GestoPago sendTx.do: HTTP {} - {}", fe.status(), detalleError);

            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, montoFinal, firmaAes,
                    "RECHAZADA", "HTTP " + fe.status() + ": " + detalleError);

            throw new ReglaNegocioException("La transacción fue rechazada por la plataforma GestoPago: " +
                    (detalleError.isBlank() ? fe.getMessage() : detalleError));
        } catch (ReglaNegocioException rne) {
            log.warn("Transacción rechazada por el proveedor GestoPago/Carrier: {}", rne.getMessage());

            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, montoFinal, firmaAes,
                    "RECHAZADA", respuestaGestoPagoRaw);

            throw rne;
        } catch (Exception ex) {
            log.error("Error de comunicación inesperado con GestoPago sendTx.do: {}", ex.getMessage(), ex);

            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, montoFinal, firmaAes,
                    "ERROR_COMUNICACION", ex.getMessage());

            throw new ReglaNegocioException("No se pudo completar la transacción con GestoPago: " + ex.getMessage());
        }

        BigDecimal saldoAnterior = cuenta.getSaldo();
        Cuenta cuentaActualizada = cuentaService.debitarSaldo(cuenta.getNumeroCuenta(), montoFinal);

        registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, montoFinal, firmaAes,
                "EXITOSA", respuestaGestoPagoRaw);

        return CompraResponseDto.builder()
                .numeroCuenta(cuenta.getNumeroCuenta())
                .saldoAnterior(saldoAnterior)
                .montoDebitado(montoFinal)
                .nuevoSaldo(cuentaActualizada.getSaldo())
                .upc(upc)
                .horaLocal(horaLocal)
                .firmaAes(firmaAes)
                .estatus("EXITOSA")
                .respuestaGestoPago(respuestaObj)
                .build();
    }

    private void validarRespuestaGestoPago(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new ReglaNegocioException("La plataforma GestoPago devolvió una respuesta vacía.");
        }

        String trimmed = rawResponse.trim();
        if (trimmed.startsWith("<")) {
            boolean esAprobada = trimmed.contains("<CODIGO>01</CODIGO>") ||
                    trimmed.contains("<CODIGO> 01 </CODIGO>") ||
                    trimmed.contains("<CODIGO_MENSAJE>00</CODIGO_MENSAJE>") ||
                    trimmed.contains("<CODIGO>00</CODIGO>");

            if (esAprobada && !trimmed.contains("<NUM_AUTORIZACION>-1</NUM_AUTORIZACION>")) {
                log.info("GestoPago autorizó la transacción exitosamente con código de éxito.");
                return;
            }

            String msg = "Por el momento el carrier no responde, favor de intentar mas tarde.";
            int textStart = trimmed.indexOf("<TEXTO>");
            int textEnd = trimmed.indexOf("</TEXTO>");
            if (textStart != -1 && textEnd != -1) {
                String subText = trimmed.substring(textStart + 7, textEnd).trim();
                if (!subText.isBlank()) {
                    msg = subText;
                }
            } else {
                int msgStart = trimmed.indexOf("<MENSAJE>");
                int msgEnd = trimmed.indexOf("</MENSAJE>");
                if (msgStart != -1 && msgEnd != -1) {
                    String sub = trimmed.substring(msgStart + 9, msgEnd).trim();
                    if (!sub.isBlank() && !sub.contains("<")) {
                        msg = sub;
                    }
                }
            }

            if (trimmed.contains("<NUM_AUTORIZACION>-1</NUM_AUTORIZACION>") ||
                    trimmed.contains("<NUM_AUTORIZACION> -1</NUM_AUTORIZACION>") ||
                    trimmed.contains("<CODIGO_MENSAJE>03</CODIGO_MENSAJE>") ||
                    trimmed.contains("<CODIGO>02</CODIGO>") ||
                    trimmed.contains("<CODIGO>03</CODIGO>") ||
                    trimmed.contains("<AUTORIZACION>")) {
                throw new ReglaNegocioException("La transacción fue rechazada por el proveedor: " + msg);
            }
            return;
        } else if (trimmed.startsWith("{")) {
            try {
                JsonNode node = objectMapper.readTree(trimmed);
                if (node.has("codigo") && node.get("codigo").asInt() != 200) {
                    String msg = node.has("mensaje") ? node.get("mensaje").asText() : "Error en transacción";
                    throw new ReglaNegocioException("La transacción fue rechazada: " + msg);
                }
                if (node.has("NUM_AUTORIZACION") && "-1".equals(node.get("NUM_AUTORIZACION").asText().trim())) {
                    String msg = node.has("MENSAJE") ? node.get("MENSAJE").asText() : "Rechazado por el carrier";
                    throw new ReglaNegocioException("La transacción fue rechazada por el proveedor: " + msg);
                }
            } catch (ReglaNegocioException rne) {
                throw rne;
            } catch (Exception e) {
                log.warn("No se pudo parsear JSON de respuesta GestoPago: {}", e.getMessage());
            }
        }
    }

    private BigDecimal determinarMonto(CompraServicioRequest request) {
        BigDecimal monto = request.getMonto();

        Optional<GestoPagoProducto> prodOpt = productoRepository.findById(request.getIdProducto());
        if (prodOpt.isEmpty()) {
            prodOpt = productoRepository.findByCodigoProducto(String.valueOf(request.getIdProducto()));
        }

        if (prodOpt.isPresent()) {
            GestoPagoProducto producto = prodOpt.get();
            if (producto.getPrecio() != null && producto.getPrecio().compareTo(BigDecimal.ZERO) > 0) {
                monto = producto.getPrecio();
                log.info("Monto obtenido del catálogo para producto {}: ${}", producto.getCodigoProducto(), monto);
            }
        }

        if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("El monto a pagar debe ser mayor a cero. Especifique el monto o seleccione un producto con precio fijado.");
        }
        return monto;
    }

    private void registrarTransaccion(String numeroCuenta, String correoUsuario, GestoPagoTxRequest payload,
                                      BigDecimal montoCobrado, String firmaAes, String estatus, String respuesta) {
        try {
            GestoPagoTransaccion tx = GestoPagoTransaccion.builder()
                    .numeroCuenta(numeroCuenta)
                    .correoUsuario(correoUsuario)
                    .idProducto(payload.getIdProducto())
                    .idServicio(payload.getIdServicio())
                    .telefono(payload.getTelefono())
                    .horaLocal(payload.getHoraLocal())
                    .referencia(payload.getReferencia() != null ? payload.getReferencia() : "")
                    .montoPago(montoCobrado)
                    .upc(payload.getUpc())
                    .unidad(payload.getUnidad())
                    .firmaAes(firmaAes)
                    .estatus(estatus)
                    .respuestaGestopago(respuesta)
                    .build();
            transaccionRepository.save(tx);
        } catch (Exception e) {
            log.error("Fallo al registrar historial de transacción en BD: {}", e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public List<GestoPagoTransaccion> consultarHistorialPorCuenta(String numeroCuenta) {
        return transaccionRepository.findByNumeroCuentaOrderByFechaCreacionDesc(numeroCuenta);
    }
}
