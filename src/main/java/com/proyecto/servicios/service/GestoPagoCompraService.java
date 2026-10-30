package com.proyecto.servicios.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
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
import com.proyecto.servicios.model.gestopago.GestoPagoAutorizacionXmlResponse;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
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

    @Value("${gestopago.crypto.key:R2VzdG9QYWdvS2V5MjAyNg==}")
    private String aesKey;

    @Value("${gestopago.crypto.iv:R2VzdG9QYWdvSVZfMjAyNg==}")
    private String aesIv;

    @Value("${gestopago.auth.api-key:YSX1HpAFum4TpCecyFBxs4eIjAlbhKqK6fpcSQp8}")
    private String apiKey;

    @Value("${gestopago.tx.unidad-default:SucursalCentro}")
    private String unidadDefault;

    @Value("${gestopago.tx.mock-mode:false}")
    private boolean mockMode;

    /**
     * Flujo Paso a Paso para la Compra:
     * 1. Obtener Datos Iniciales y Validaciones Previas (Sesión, NumCuenta, Monto, Saldo, Cuenta Activa, 2FA/PIN).
     * 2. Obtener Token de Autorización (Bearer Token vigente).
     * 3. Generar la Firma (Firma / AES Encryption CBC con PKCS5Padding).
     * 4. Construir y Enviar la Transacción (sendTx.do) y aplicar débito tras respuesta favorable.
     */
    @Transactional
    public CompraResponseDto procesarCompra(CompraServicioRequest request) {
        log.info("Iniciando flujo de compra para producto={} y servicio={}", request.getIdProducto(), request.getIdServicio());

        // =========================================================================
        // 1. OBTENER DATOS INICIALES Y VALIDACIONES PREVIAS
        // =========================================================================

        // 1.1 Obtener correo de la sesión activa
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

        // 1.2 NumCuenta: Consultarlo de la sesión activa del usuario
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

        // 1.3 Validación de Cuenta Activa
        if (cuenta.getEstatus() != EstatusCuenta.ACTIVA) {
            throw new ReglaNegocioException("La cuenta bancaria " + cuenta.getNumeroCuenta() +
                    " no está disponible para operaciones. Estatus actual: " + cuenta.getEstatus());
        }

        // 1.4 Monto: Consultarlo del producto o servicio que el usuario desea adquirir
        BigDecimal montoFinal = determinarMonto(request);

        // 1.5 Validación de Saldo
        if (cuenta.getSaldo().compareTo(montoFinal) < 0) {
            throw new ReglaNegocioException(String.format(
                    "Saldo insuficiente. La cuenta %s cuenta con $%.2f y el monto requerido es $%.2f.",
                    cuenta.getNumeroCuenta(), cuenta.getSaldo(), montoFinal));
        }

        // 1.6 Segundo Factor de Autenticación (2FA / PIN)
        pinService.validarPin(usuario.getCorreo(), request.getPin());

        // =========================================================================
        // 2. OBTENER TOKEN DE AUTORIZACIÓN
        // =========================================================================
        String bearerToken = tokenService.obtenerBearerTokenValido();
        log.info("Token de autorización GestoPago verificado exitosamente.");

        // =========================================================================
        // 3. GENERAR LA FIRMA (FIRMA / AES ENCRYPTION)
        // =========================================================================
        String horaLocal = LocalDateTime.now().format(HORA_LOCAL_FORMATTER);
        String upc = (request.getUpc() != null && !request.getUpc().isBlank())
                ? request.getUpc().trim()
                : "UPC" + (System.currentTimeMillis() % 10000000000L);
        String unidad = (request.getUnidad() != null && !request.getUnidad().isBlank())
                ? request.getUnidad().trim()
                : unidadDefault;

        String cadenaAFirmar = String.format("%d|%d|%s|%s|%s|%.2f|%s|%s",
                request.getIdProducto(),
                request.getIdServicio(),
                request.getTelefono().trim(),
                horaLocal,
                request.getReferencia().trim(),
                montoFinal.doubleValue(),
                upc,
                unidad
        );

        String firmaAes;
        try {
            firmaAes = AesEncryption.encrypt(cadenaAFirmar, aesKey, aesIv);
            log.info("Firma AES generada correctamente para UPC={}", upc);
        } catch (Exception e) {
            log.error("Error al generar firma AES con algoritmo CBC/PKCS5Padding: {}", e.getMessage(), e);
            throw new ReglaNegocioException("Error de seguridad al generar el cifrado de la transacción: " + e.getMessage());
        }

        // =========================================================================
        // 4. CONSTRUIR Y ENVIAR LA TRANSACCIÓN (sendTx.do)
        // =========================================================================
        GestoPagoTxRequest txPayload = GestoPagoTxRequest.builder()
                .idProducto(request.getIdProducto())
                .idServicio(request.getIdServicio())
                .telefono(request.getTelefono().trim())
                .horaLocal(horaLocal)
                .referencia(request.getReferencia().trim())
                .montoPago(montoFinal.doubleValue())
                .upc(upc)
                .unidad(unidad)
                .build();

        String respuestaGestoPagoRaw = "";
        Object respuestaObj = null;
        try {
            if (mockMode) {
                log.info("[MOCK MODE ACTIVADO] Simulando respuesta exitosa de GestoPago sendTx");
                respuestaGestoPagoRaw = String.format("{\"codigo\":200,\"mensaje\":\"Transaccion exitosa simulada\",\"folio\":\"FOL-%s\"}", upc);
            } else {
                respuestaGestoPagoRaw = transaccionClient.sendTx(
                        "Bearer " + bearerToken,
                        "application/json",
                        firmaAes,
                        apiKey,
                        txPayload
                );
            }

            try {
                respuestaObj = objectMapper.readValue(respuestaGestoPagoRaw, Object.class);
            } catch (Exception ex) {
                respuestaObj = respuestaGestoPagoRaw;
            }

            // Validar que la respuesta de GestoPago sea aprobatoria ANTES de debitar la cuenta
            validarRespuestaGestoPago(respuestaGestoPagoRaw);

        } catch (FeignException fe) {
            String detalleError = fe.contentUTF8();
            log.error("Error Feign al consumir GestoPago sendTx.do: HTTP {} - {}", fe.status(), detalleError);

            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, firmaAes,
                    "RECHAZADA", "HTTP " + fe.status() + ": " + detalleError);

            throw new ReglaNegocioException("La transacción fue rechazada por la plataforma GestoPago: " +
                    (detalleError.isBlank() ? fe.getMessage() : detalleError));
        } catch (ReglaNegocioException rne) {
            log.warn("Transacción rechazada por el proveedor GestoPago/Carrier: {}", rne.getMessage());

            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, firmaAes,
                    "RECHAZADA", respuestaGestoPagoRaw);

            throw rne;
        } catch (Exception ex) {
            log.error("Error de comunicación inesperado con GestoPago sendTx.do: {}", ex.getMessage(), ex);

            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, firmaAes,
                    "ERROR_COMUNICACION", ex.getMessage());

            throw new ReglaNegocioException("No se pudo completar la transacción con GestoPago: " + ex.getMessage());
        }

        // 4.1 Débito bancario tras confirmación exitosa
        BigDecimal saldoAnterior = cuenta.getSaldo();
        Cuenta cuentaActualizada = cuentaService.debitarSaldo(cuenta.getNumeroCuenta(), montoFinal);

        // 4.2 Guardar auditoría de la transacción exitosa
        registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, firmaAes,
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

    /**
     * Valida la respuesta devuelta por sendTx.do de GestoPago.
     * Si la autorización contiene NUM_AUTORIZACION = -1 (fallo de carrier / rechazo)
     * o códigos de error, lanza ReglaNegocioException para abortar el débito de la cuenta bancaria.
     */
    private void validarRespuestaGestoPago(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new ReglaNegocioException("La plataforma GestoPago devolvió una respuesta vacía.");
        }

        String trimmed = rawResponse.trim();
        if (trimmed.startsWith("<")) {
            // Manejo de respuesta en formato XML (<AUTORIZACION>)
            try {
                XmlMapper xmlMapper = new XmlMapper();
                GestoPagoAutorizacionXmlResponse xmlResp = xmlMapper.readValue(trimmed, GestoPagoAutorizacionXmlResponse.class);
                if (xmlResp != null) {
                    String numAut = xmlResp.getNumAutorizacion() != null ? xmlResp.getNumAutorizacion().trim() : null;
                    String codigoMensaje = xmlResp.getCodigoMensaje() != null ? xmlResp.getCodigoMensaje().trim() : null;
                    String msg = (xmlResp.getMensaje() != null && !xmlResp.getMensaje().isBlank())
                            ? xmlResp.getMensaje().trim()
                            : "Transacción no autorizada por el proveedor.";

                    // NUM_AUTORIZACION = -1 o negativo indica rechazo explícito por GestoPago / Carrier
                    if (numAut == null || "-1".equals(numAut) || numAut.startsWith("-") || "0".equals(numAut)) {
                        log.warn("Transacción GestoPago rechazada: numAutorizacion={}, codigoMensaje={}, mensaje={}",
                                numAut, codigoMensaje, msg);
                        throw new ReglaNegocioException("La transacción fue rechazada por el proveedor: " + msg);
                    }
                }
            } catch (ReglaNegocioException rne) {
                throw rne;
            } catch (Exception e) {
                log.error("Error al procesar XML de respuesta GestoPago: {}", e.getMessage());
                if (trimmed.contains("<NUM_AUTORIZACION>-1</NUM_AUTORIZACION>") ||
                        trimmed.contains("<NUM_AUTORIZACION> -1</NUM_AUTORIZACION>") ||
                        trimmed.contains("-1</NUM_AUTORIZACION>")) {
                    throw new ReglaNegocioException("La transacción fue rechazada por el carrier / GestoPago: Por el momento el carrier no responde.");
                }
            }
        } else if (trimmed.startsWith("{")) {
            // Manejo de respuesta en formato JSON (Modo mock o API REST)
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

        // Consultar el catálogo local si el monto no fue especificado o para validar coherencia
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
                                      String firmaAes, String estatus, String respuesta) {
        try {
            GestoPagoTransaccion tx = GestoPagoTransaccion.builder()
                    .numeroCuenta(numeroCuenta)
                    .correoUsuario(correoUsuario)
                    .idProducto(payload.getIdProducto())
                    .idServicio(payload.getIdServicio())
                    .telefono(payload.getTelefono())
                    .horaLocal(payload.getHoraLocal())
                    .referencia(payload.getReferencia())
                    .montoPago(BigDecimal.valueOf(payload.getMontoPago()))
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
