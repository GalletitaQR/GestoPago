package com.proyecto.servicios.config.security;

import com.proyecto.servicios.entity.banco.Cliente;
import com.proyecto.servicios.entity.banco.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    @Test
    void noPermiteIniciarConClaveFaltanteODemasiadoCorta() {
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecret", "weak-secret");
        ReflectionTestUtils.setField(jwtService, "jwtExpirationMs", 60_000L);

        assertThrows(IllegalStateException.class, jwtService::validarConfiguracion);
    }

    @Test
    void aceptaClaveAleatoriaDeLongitudMinima() {
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecret", "x".repeat(64));
        ReflectionTestUtils.setField(jwtService, "jwtExpirationMs", 60_000L);

        assertDoesNotThrow(jwtService::validarConfiguracion);
    }

    @Test
    void tokenIncluyeIdentificadorDeSesionYUsuario() {
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "jwtSecret",
                "test-secret-that-is-long-enough-to-use-in-unit-tests-1234567890");
        ReflectionTestUtils.setField(jwtService, "jwtExpirationMs", 60_000L);
        Usuario usuario = Usuario.builder()
                .id(42L)
                .correo("cliente@example.com")
                .cliente(Cliente.builder().id(10L).activo(true).build())
                .build();

        String token = jwtService.generarToken(usuario);

        assertTrue(jwtService.validarToken(token));
        assertEquals(42L, jwtService.obtenerUsuarioIdDesdeToken(token));
        assertNotNull(jwtService.obtenerIdSesionDesdeToken(token));
    }
}
