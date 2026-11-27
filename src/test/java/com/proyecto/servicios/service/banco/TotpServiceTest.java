package com.proyecto.servicios.service.banco;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class TotpServiceTest {

    private final TotpService service = new TotpService();

    TotpServiceTest() {
        ReflectionTestUtils.setField(service, "jwtSecret",
                "test-secret-that-is-long-enough-to-use-in-unit-tests-1234567890");
    }

    @Test
    void generarSecretoProduceUnSecretoBase32Compatible() {
        String secreto = service.generarSecreto();

        assertEquals(32, secreto.length());
        assertTrue(secreto.matches("[A-Z2-7]+"));
    }

    @Test
    void validarCodigoAceptaElCodigoDelPeriodoActualYRechazaFormatoInvalido() {
        String secreto = service.generarSecreto();
        long periodo = Instant.now().getEpochSecond() / 30;
        String codigo = service.generarCodigo(secreto, periodo);

        assertTrue(service.validarCodigo(secreto, codigo));
        assertFalse(service.validarCodigo(secreto, "12345"));
    }

    @Test
    void generarCodigoCoincideConVectorRfc6238CompatibleConGoogleAuthenticator() {
        assertEquals(
                "287082",
                service.generarCodigo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", 1));
    }

    @Test
    void secretoCifradoSePuedeRecuperarSinGuardarElValorEnClaro() {
        String secreto = service.generarSecreto();
        String cifrado = service.cifrarSecreto(secreto);

        assertNotEquals(secreto, cifrado);
        assertEquals(secreto, service.descifrarSecreto(cifrado));
    }
}
