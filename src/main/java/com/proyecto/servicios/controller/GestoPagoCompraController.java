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
public class GestoPagoCompraController {

    @Autowired
    private GestoPagoCompraService compraService;

    @Autowired
    private PinAutorizacionService pinService;

    @Autowired
    private SecurityHelper securityHelper;

    @Autowired
    private com.proyecto.servicios.repositorys.banco.UsuarioRepository usuarioRepository;

    @Autowired
    private com.proyecto.servicios.repositorys.banco.CuentaRepository cuentaRepository;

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

    @PostMapping(value = "/ejecutar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<CompraResponseDto>> ejecutarCompra(
            @Valid @RequestBody CompraServicioRequest request) {

        CompraResponseDto resultado = compraService.procesarCompra(request);
        return ResponseEntity.ok(GenericDataResponse.exito("Compra procesada exitosamente.", resultado));
    }

    @PostMapping(value = "/historial", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<List<GestoPagoTransaccion>>> consultarHistorial(
            @RequestBody(required = false) Map<String, String> request) {

        String numeroCuenta = (request != null) ? request.get("numeroCuenta") : null;
        if (numeroCuenta == null || numeroCuenta.isBlank()) {
            String correoAutenticado = securityHelper.obtenerCorreoAutenticado();
            if (correoAutenticado != null && !correoAutenticado.isBlank()) {
                var usuario = usuarioRepository.findByCorreo(correoAutenticado).orElse(null);
                if (usuario != null && usuario.getCliente() != null) {
                    var cuentas = cuentaRepository.findByClienteId(usuario.getCliente().getId());
                    numeroCuenta = cuentas.stream()
                            .filter(c -> c.getEstatus() == com.proyecto.servicios.entity.banco.EstatusCuenta.ACTIVA)
                            .map(com.proyecto.servicios.entity.banco.Cuenta::getNumeroCuenta)
                            .findFirst()
                            .orElse(null);
                }
            }
        }

        if (numeroCuenta == null || numeroCuenta.isBlank()) {
            return ResponseEntity.badRequest().body(new GenericDataResponse<>(
                    HttpStatus.BAD_REQUEST.value(),
                    "No se pudo determinar el número de cuenta bancaria activa.",
                    null
            ));
        }

        List<GestoPagoTransaccion> historial = compraService.consultarHistorialPorCuenta(numeroCuenta.trim());
        return ResponseEntity.ok(GenericDataResponse.exito("Historial consultado exitosamente.", historial));
    }
}
