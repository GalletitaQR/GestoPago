package com.proyecto.servicios.controller;

import com.proyecto.servicios.config.security.SecurityHelper;
import com.proyecto.servicios.entity.gestopago.GestoPagoTransaccion;
import com.proyecto.servicios.model.GenericDataResponse;
import com.proyecto.servicios.model.gestopago.CompraResponseDto;
import com.proyecto.servicios.model.gestopago.CompraServicioRequest;
import com.proyecto.servicios.model.gestopago.PinSolicitadoResponseDto;
import com.proyecto.servicios.model.gestopago.SolicitarPinRequest;
import com.proyecto.servicios.service.GestoPagoCompraService;
import com.proyecto.servicios.service.PinAutorizacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/gestopago/compra")
@Validated
@CrossOrigin(origins = "*")
@Tag(name = "Transacciones y Compra GestoPago (2FA & AES)", description = "Endpoints para el flujo transaccional de compras y pagos de servicios con validación bancaria, 2FA por correo, cifrado AES y comunicación con sendTx.do.")
public class GestoPagoCompraController {

    @Autowired
    private GestoPagoCompraService compraService;

    @Autowired
    private PinAutorizacionService pinService;

    @Autowired
    private SecurityHelper securityHelper;

    /**
     * Paso 1.6: Solicitar PIN de Autorización (2FA) por correo electrónico.
     */
    @Operation(
            summary = "Solicitar PIN de autorización (2FA) por correo",
            description = "Genera un código PIN de 6 dígitos con validez de 5 minutos y lo envía al correo registrado del usuario para autorizar la compra."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "PIN generado y enviado exitosamente"),
            @ApiResponse(responseCode = "400", description = "Parámetros inválidos o correo no especificado"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado")
    })
    @PostMapping(value = "/solicitar-pin", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<PinSolicitadoResponseDto>> solicitarPin(
            @Valid @RequestBody(required = false) SolicitarPinRequest request) {

        String correoDestino = null;
        if (request != null && request.getCorreo() != null && !request.getCorreo().isBlank()) {
            correoDestino = request.getCorreo().trim();
        } else {
            correoDestino = securityHelper.obtenerCorreoAutenticado();
        }

        if (correoDestino == null || correoDestino.isBlank()) {
            return ResponseEntity.badRequest().body(new GenericDataResponse<>(
                    HttpStatus.BAD_REQUEST.value(),
                    "Debe iniciar sesión con token JWT o especificar un correo para enviar el PIN.",
                    null
            ));
        }

        PinSolicitadoResponseDto resultado = pinService.generarYEnviarPin(
                correoDestino,
                request != null ? request.getMonto() : null,
                request != null ? request.getConcepto() : null
        );

        return ResponseEntity.ok(GenericDataResponse.exito(resultado.getMensaje(), resultado));
    }

    /**
     * Flujo Completo: Ejecutar Compra / Pago de Servicio.
     */
    @Operation(
            summary = "Ejecutar compra o pago de servicio (sendTx.do)",
            description = "Valida sesión bancaria, saldo, estatus activo de la cuenta, PIN de 2FA, obtiene token Bearer de GestoPago, genera firma AES en modo CBC/PKCS5Padding, envía la transacción y aplica el débito en la cuenta del usuario."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Compra procesada exitosamente y débito bancario aplicado"),
            @ApiResponse(responseCode = "400", description = "Validaciones de saldo, PIN incorrecto o cuenta inactiva"),
            @ApiResponse(responseCode = "403", description = "Usuario no autenticado o cuenta no perteneciente al usuario")
    })
    @PostMapping(value = "/ejecutar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<CompraResponseDto>> ejecutarCompra(
            @Valid @RequestBody CompraServicioRequest request) {

        CompraResponseDto resultado = compraService.procesarCompra(request);
        return ResponseEntity.ok(GenericDataResponse.exito("Compra procesada exitosamente.", resultado));
    }

    /**
     * Consulta de historial de transacciones de una cuenta bancaria.
     */
    @Operation(
            summary = "Consultar historial de transacciones de una cuenta",
            description = "Obtiene el historial de compras y pagos de servicios registrados para el número de cuenta proporcionado en el cuerpo de la petición."
    )
    @PostMapping(value = "/historial", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<List<GestoPagoTransaccion>>> consultarHistorial(
            @RequestBody Map<String, String> request) {

        String numeroCuenta = request.get("numeroCuenta");
        if (numeroCuenta == null || numeroCuenta.isBlank()) {
            return ResponseEntity.badRequest().body(new GenericDataResponse<>(
                    HttpStatus.BAD_REQUEST.value(),
                    "El número de cuenta es obligatorio en el cuerpo de la petición.",
                    null
            ));
        }

        List<GestoPagoTransaccion> historial = compraService.consultarHistorialPorCuenta(numeroCuenta.trim());
        return ResponseEntity.ok(GenericDataResponse.exito("Historial consultado exitosamente.", historial));
    }
}
