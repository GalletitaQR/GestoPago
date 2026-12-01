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
import com.proyecto.servicios.exception.banco.GestoPagoResultadoIndeterminadoException;
import com.proyecto.servicios.exception.banco.GestoPagoRechazoException;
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
import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class GestoPagoCompraService {

    private static final DateTimeFormatter HORA_LOCAL_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final Pattern XML_CODIGO_PATTERN = Pattern.compile(
            "<(?:CODIGO|CODIGO_MENSAJE)>\\s*([^<]+?)\\s*</(?:CODIGO|CODIGO_MENSAJE)>",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern XML_AUTORIZACION_PATTERN = Pattern.compile(
            "<NUM_AUTORIZACION>\\s*([^<]+?)\\s*</NUM_AUTORIZACION>",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern XML_ID_TX_PATTERN = Pattern.compile(
            "<ID_TX>\\s*([^<]+?)\\s*</ID_TX>",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern XML_TEXTO_PATTERN = Pattern.compile(
            "<TEXTO>\\s*(.*?)\\s*</TEXTO>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );
    private static final Pattern XML_MENSAJE_PATTERN = Pattern.compile(
            "<MENSAJE>\\s*(.*?)\\s*</MENSAJE>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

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

    @Value("${gestopago.crypto.key:}")
    private String aesKey;

    @Value("${gestopago.crypto.iv:}")
    private String aesIv;

    @Value("${gestopago.auth.api-key:}")
    private String apiKey;

    @Value("${gestopago.tx.unidad-default:083}")
    private String unidadDefault;

    @Value("${gestopago.tx.mock-mode:false}")
    private boolean mockMode;

    @Transactional(noRollbackFor = {
            GestoPagoResultadoIndeterminadoException.class,
            GestoPagoRechazoException.class
    })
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

        GestoPagoProducto producto = obtenerProducto(request);
        String upc = (request.getUpc() != null && !request.getUpc().isBlank())
                ? request.getUpc().trim()
                : "UPC" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        BigDecimal montoFinal;
        try {
            montoFinal = determinarMonto(request, producto);
        } catch (ReglaNegocioException exception) {
            throw rechazoConContexto(producto, upc, exception.getMessage());
        }

        if (cuenta.getSaldo().compareTo(montoFinal) < 0) {
            throw rechazoConContexto(producto, upc, String.format(
                    "Saldo insuficiente. La cuenta %s cuenta con $%.2f y el monto requerido es $%.2f.",
                    cuenta.getNumeroCuenta(), cuenta.getSaldo(), montoFinal));
        }

        try {
            pinService.validarPin(usuario.getCorreo(), request.getPin());
        } catch (ReglaNegocioException exception) {
            throw rechazoConContexto(producto, upc, exception.getMessage());
        }

        String bearerToken = tokenService.obtenerBearerTokenValido();
        log.info("Token de autorización GestoPago verificado exitosamente.");

        String horaLocal = LocalDateTime.now(ZoneId.of("America/Mexico_City")).format(HORA_LOCAL_FORMATTER);
        String unidad = (request.getUnidad() != null && !request.getUnidad().isBlank())
                ? request.getUnidad().trim()
                : unidadDefault;

        boolean esServicio = producto.getTipoFront() == 2;
        String referenciaFinal = esServicio ? request.getReferencia().trim() : null;
        BigDecimal montoPagoFinal = esServicio ? request.getMonto() : null;

        GestoPagoTxRequest txPayload = GestoPagoTxRequest.builder()
                .idProducto(Integer.valueOf(producto.getCodigoProducto()))
                .idServicio(producto.getIdServicio())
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
        formParams.add("random", java.util.UUID.randomUUID().toString().replace("-", ""));
        formParams.add("signed", firmaAes);

        String respuestaGestoPagoRaw = "";
        Object respuestaObj = null;
        try {
            if (mockMode) {
                log.info("[MOCK MODE ACTIVADO] Simulando respuesta exitosa de GestoPago sendTx");
                respuestaGestoPagoRaw = String.format(
                        "<RESPONSE><ID_TX>MOCK-%s</ID_TX><NUM_AUTORIZACION>1</NUM_AUTORIZACION>"
                                + "<MENSAJE><CODIGO>01</CODIGO><TEXTO>Transacción simulada</TEXTO></MENSAJE></RESPONSE>",
                        upc
                );
            } else {
                respuestaGestoPagoRaw = transaccionClient.sendTx(
                        "Bearer " + bearerToken,
                        (apiKey != null && !apiKey.isBlank()) ? apiKey.trim() : null,
                        formParams
                );
            }

            try {
                respuestaObj = objectMapper.readValue(respuestaGestoPagoRaw, Object.class);
            } catch (Exception ex) {
                respuestaObj = respuestaGestoPagoRaw;
            }

            validarRespuestaGestoPago(respuestaGestoPagoRaw);

        } catch (FeignException fe) {
            log.error("Error Feign al consumir GestoPago sendTx.do: HTTP {}", fe.status());
            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, montoFinal, firmaAes,
                    "INDETERMINADA", "HTTP " + fe.status());

            throw new GestoPagoResultadoIndeterminadoException(
                    "No se pudo confirmar el resultado de GestoPago. No reenvíes la operación hasta verificarla con el proveedor.");
        } catch (GestoPagoResultadoIndeterminadoException e) {
            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, montoFinal, firmaAes,
                    "INDETERMINADA", respuestaGestoPagoRaw);
            throw e;
        } catch (ReglaNegocioException rne) {
            log.warn("Transacción rechazada por el proveedor GestoPago/Carrier: {}", rne.getMessage());

            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, montoFinal, firmaAes,
                    "RECHAZADA", respuestaGestoPagoRaw);

            throw rechazoConContexto(producto, upc, rne.getMessage());
        } catch (Exception ex) {
            log.error("Error de comunicación inesperado con GestoPago sendTx.do: {}", ex.getMessage(), ex);

            registrarTransaccion(cuenta.getNumeroCuenta(), usuario.getCorreo(), txPayload, montoFinal, firmaAes,
                    "INDETERMINADA", "Error de comunicación; resultado sin confirmar.");

            throw new GestoPagoResultadoIndeterminadoException(
                    "No se pudo confirmar el resultado de GestoPago. No reenvíes la operación hasta verificarla con el proveedor.");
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

    private GestoPagoRechazoException rechazoConContexto(
            GestoPagoProducto producto, String upc, String razon) {
        String leyenda = producto.getDescripcion() == null || producto.getDescripcion().isBlank()
                ? "Sin nota adicional para este producto."
                : producto.getDescripcion();
        return new GestoPagoRechazoException(
                razon,
                upc,
                producto.getNombre(),
                leyenda
        );
    }

    private void validarRespuestaGestoPago(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new ReglaNegocioException("La plataforma GestoPago devolvió una respuesta vacía.");
        }

        String trimmed = rawResponse.trim();
        if (trimmed.startsWith("<")) {
            String codigo = extraerGrupo(XML_CODIGO_PATTERN, trimmed);
            String autorizacion = extraerGrupo(XML_AUTORIZACION_PATTERN, trimmed);
            String idTransaccion = extraerGrupo(XML_ID_TX_PATTERN, trimmed);
            if ("01".equals(codigo)
                    && idTransaccion != null && !idTransaccion.isBlank() && !"-1".equals(idTransaccion)
                    && autorizacion != null && !autorizacion.isBlank()
                    && !"0".equals(autorizacion) && !"-1".equals(autorizacion)) {
                log.info("GestoPago autorizó la transacción exitosamente con código de éxito.");
                return;
            }

            String msg = extraerGrupo(XML_TEXTO_PATTERN, trimmed);
            if (msg == null || msg.isBlank()) {
                msg = extraerGrupo(XML_MENSAJE_PATTERN, trimmed);
                if (msg != null) {
                    msg = msg.replaceAll("<[^>]+>", "").trim();
                }
            }
            if (msg == null || msg.isBlank()) {
                msg = "GestoPago no confirmó la autorización de la transacción.";
            }
            if ("02".equals(codigo)) {
                throw new GestoPagoRechazoException("La transacción fue rechazada por el proveedor: " + msg);
            }
            throw resultadoIndeterminado(msg);
        } else if (trimmed.startsWith("{")) {
            try {
                JsonNode node = objectMapper.readTree(trimmed);
                String codigo = node.has("codigo") ? node.get("codigo").asText() : null;
                String codigoMensaje = node.has("CODIGO_MENSAJE") ? node.get("CODIGO_MENSAJE").asText() : null;
                String idTransaccion = node.has("ID_TX") ? node.get("ID_TX").asText() : null;
                String autorizacion = node.has("NUM_AUTORIZACION") ? node.get("NUM_AUTORIZACION").asText() : null;
                boolean exitosa = ("01".equals(codigo) || "01".equals(codigoMensaje))
                        && idTransaccion != null && !idTransaccion.isBlank() && !"-1".equals(idTransaccion)
                        && autorizacion != null && !autorizacion.isBlank()
                        && !"0".equals(autorizacion) && !"-1".equals(autorizacion);
                if (exitosa) {
                    return;
                }
                String msg = node.has("mensaje")
                        ? node.get("mensaje").asText()
                        : "GestoPago no confirmó la autorización de la transacción.";
                if ("02".equals(codigo) || "02".equals(codigoMensaje)) {
                    throw new GestoPagoRechazoException("La transacción fue rechazada por el proveedor: " + msg);
                }
                throw resultadoIndeterminado(msg);
            } catch (JsonProcessingException e) {
                throw resultadoIndeterminado("GestoPago devolvió una respuesta JSON no válida.");
            }
        }
        throw resultadoIndeterminado("GestoPago devolvió una respuesta de transacción no reconocida.");
    }

    private GestoPagoResultadoIndeterminadoException resultadoIndeterminado(String mensaje) {
        return new GestoPagoResultadoIndeterminadoException(
                "El resultado de GestoPago es indeterminado (" + mensaje
                        + "). No reenvíes la operación hasta verificarla con el proveedor.");
    }

    private GestoPagoProducto obtenerProducto(CompraServicioRequest request) {
        GestoPagoProducto producto = productoRepository.findByCodigoProducto(String.valueOf(request.getIdProducto()))
                .orElseThrow(() -> new ReglaNegocioException("El producto no existe en el catálogo local. Sincroniza el catálogo e inténtalo de nuevo."));
        if (!Boolean.TRUE.equals(producto.getActivo())) {
            throw new ReglaNegocioException("El producto seleccionado no está activo en el catálogo GestoPago.");
        }

        if (producto.getIdServicio() == null || !producto.getIdServicio().equals(request.getIdServicio())) {
            throw new ReglaNegocioException("El idServicio no corresponde al producto seleccionado en el catálogo GestoPago.");
        }
        if (producto.getTipoFront() == null || (producto.getTipoFront() != 1 && producto.getTipoFront() != 2)) {
            throw new ReglaNegocioException("El tipo de operación del producto no es compatible con sendTx.");
        }
        return producto;
    }

    private BigDecimal determinarMonto(CompraServicioRequest request, GestoPagoProducto producto) {
        boolean esServicio = producto.getTipoFront() == 2;
        if (esServicio) {
            if (request.getReferencia() == null || request.getReferencia().isBlank()) {
                throw new ReglaNegocioException("La referencia es obligatoria para este servicio.");
            }
            if (request.getMonto() == null || request.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ReglaNegocioException("El monto de pago debe ser mayor a cero para este servicio.");
            }
            return request.getMonto();
        }

        if (request.getReferencia() != null && !request.getReferencia().isBlank()) {
            throw new ReglaNegocioException("Este producto es una recarga; no envíes referencia.");
        }
        BigDecimal montoCatalogo = producto.getPrecio();
        if (montoCatalogo == null || montoCatalogo.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("El producto de recarga no tiene un precio válido en el catálogo.");
        }
        if (request.getMonto() != null && request.getMonto().compareTo(montoCatalogo) != 0) {
            throw new ReglaNegocioException("El monto indicado no coincide con el precio del producto en el catálogo.");
        }
        return montoCatalogo;
    }

    private String extraerGrupo(Pattern pattern, String texto) {
        Matcher matcher = pattern.matcher(texto);
        return matcher.find() ? matcher.group(1).trim() : null;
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
        return transaccionRepository.findByNumeroCuentaOrderByFechaCreacionDesc(numeroCuenta).stream()
                .filter(tx -> "EXITOSA".equalsIgnoreCase(tx.getEstatus()))
                .toList();
    }
}
