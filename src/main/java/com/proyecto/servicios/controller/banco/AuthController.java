package com.proyecto.servicios.controller.banco;

import com.proyecto.servicios.model.GenericDataResponse;
import com.proyecto.servicios.model.banco.LoginRequestDto;
import com.proyecto.servicios.model.banco.LoginResponseDto;
import com.proyecto.servicios.model.banco.RecuperacionCredencialesDto.*;
import com.proyecto.servicios.model.banco.TwoFactorChallengeRequest;
import com.proyecto.servicios.model.banco.TwoFactorVerificationRequest;
import com.proyecto.servicios.service.banco.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@Validated
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping(value = "/login", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<LoginResponseDto>> login(@Valid @RequestBody LoginRequestDto request) {
        LoginResponseDto response = authService.login(request);
        String mensaje = response.isRequiere2fa()
                ? "Credenciales válidas. Complete la verificación de doble factor."
                : "Inicio de sesión exitoso.";
        return ResponseEntity.ok(GenericDataResponse.exito(mensaje, response));
    }

    @PostMapping(value = "/2fa/verificar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<LoginResponseDto>> verificar2fa(
            @Valid @RequestBody TwoFactorVerificationRequest request) {
        LoginResponseDto response = authService.verificar2fa(request);
        String mensaje = response.isRequiereConfirmacionSesion()
                ? "Ya existe una sesión activa. Confirme si desea reemplazarla."
                : "Autenticación de doble factor completada.";
        return ResponseEntity.ok(GenericDataResponse.exito(mensaje, response));
    }

    @PostMapping(value = "/sesion/reemplazar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<LoginResponseDto>> reemplazarSesion(
            @Valid @RequestBody TwoFactorChallengeRequest request) {
        LoginResponseDto response = authService.reemplazarSesion(request.getChallengeId());
        return ResponseEntity.ok(GenericDataResponse.exito("La sesión anterior se cerró y se inició una nueva.", response));
    }

    @PostMapping(value = "/password/recuperar/solicitar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Void>> solicitarRecuperacionPassword(
            @Valid @RequestBody SolicitarPasswordRequest request) {
        authService.solicitarRecuperacionPassword(request.getCorreo());
        return ResponseEntity.ok(GenericDataResponse.exito(
                "Si el correo está registrado, se ha enviado un código de verificación de 6 dígitos.", null));
    }

    @PostMapping(value = "/password/recuperar/validar-codigo", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Void>> validarCodigoRecuperacionPassword(
            @Valid @RequestBody ConfirmarRecuperar2faRequest request) {
        authService.validarCodigoRecuperacionPassword(request.getCorreo(), request.getCodigo());
        return ResponseEntity.ok(GenericDataResponse.exito(
                "Código verificado correctamente. Ahora puedes ingresar tu nueva contraseña.", null));
    }

    @PostMapping(value = "/password/recuperar/confirmar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Void>> confirmarRecuperacionPassword(
            @Valid @RequestBody ConfirmarPasswordRequest request) {
        authService.confirmarRecuperacionPassword(request.getCorreo(), request.getCodigo(), request.getNuevaPassword());
        return ResponseEntity.ok(GenericDataResponse.exito(
                "Contraseña actualizada exitosamente. Inicie sesión con su nueva contraseña.", null));
    }

    @PostMapping(value = "/2fa/recuperar/solicitar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Void>> solicitarRecuperacion2fa(
            @Valid @RequestBody SolicitarRecuperar2faRequest request) {
        authService.solicitarRecuperacion2fa(request.getCorreo(), request.getPassword());
        return ResponseEntity.ok(GenericDataResponse.exito(
                "Se ha enviado un código de verificación a su correo para recuperar el segundo factor (2FA).", null));
    }

    @PostMapping(value = "/2fa/recuperar/confirmar", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<LoginResponseDto>> confirmarRecuperacion2fa(
            @Valid @RequestBody ConfirmarRecuperar2faRequest request) {
        LoginResponseDto response = authService.confirmarRecuperacion2fa(request.getCorreo(), request.getCodigo());
        return ResponseEntity.ok(GenericDataResponse.exito(
                "Segundo factor restablecido. Escanee el nuevo código QR para registrar su dispositivo.", response));
    }

    @PostMapping(value = "/logout", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericDataResponse<Void>> logout(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401).body(new GenericDataResponse<>(401, "No hay una sesión activa.", null));
        }
        authService.cerrarSesion(authentication.getName());
        return ResponseEntity.ok(GenericDataResponse.exito("Sesión cerrada correctamente.", null));
    }
}
