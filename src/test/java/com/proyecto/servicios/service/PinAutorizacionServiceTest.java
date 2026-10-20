package com.proyecto.servicios.service;

import com.proyecto.servicios.exception.banco.ReglaNegocioException;
import com.proyecto.servicios.model.gestopago.PinSolicitadoResponseDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Pruebas Unitarias - PinAutorizacionService (2FA)")
class PinAutorizacionServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @InjectMocks
    private PinAutorizacionService pinService;

    private final String correo = "usuario.prueba@banco.com";

    @Test
    @DisplayName("Debe generar y enviar PIN exitosamente")
    void testGenerarYEnviarPinExitoso() {
        PinSolicitadoResponseDto response = pinService.generarYEnviarPin(correo, new BigDecimal("150.00"), "Recarga Telcel");

        assertNotNull(response);
        assertNotNull(response.getCorreoDestino());
        assertTrue(response.getCorreoDestino().contains("@"));
        assertEquals(300, response.getExpiraEnSegundos());
    }

    @Test
    @DisplayName("Debe fallar al validar con PIN incorrecto")
    void testValidarPinIncorrecto() {
        pinService.generarYEnviarPin(correo, new BigDecimal("100.00"), "Servicio");

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                pinService.validarPin(correo, "000000")
        );
        assertEquals("El PIN de autorización ingresado es incorrecto.", ex.getMessage());
    }

    @Test
    @DisplayName("Debe fallar al validar PIN sin haberlo solicitado")
    void testValidarPinSinSolicitar() {
        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class, () ->
                pinService.validarPin("otro@correo.com", "123456")
        );
        assertTrue(ex.getMessage().contains("ha expirado o no ha sido solicitado"));
    }

    @Test
    @DisplayName("Debe fallar si no se proporciona correo o PIN")
    void testValidacionesParametrosRequeridos() {
        assertThrows(ReglaNegocioException.class, () -> pinService.generarYEnviarPin("", null, null));
        assertThrows(ReglaNegocioException.class, () -> pinService.validarPin(correo, ""));
    }
}
