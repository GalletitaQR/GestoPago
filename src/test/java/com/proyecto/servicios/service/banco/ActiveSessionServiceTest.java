package com.proyecto.servicios.service.banco;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class ActiveSessionServiceTest {

    @Test
    void soloElIdentificadorDeSesionRegistradoPermaneceActivo() {
        ActiveSessionService service = new ActiveSessionService();
        ReflectionTestUtils.setField(service, "expiracionJwtMs", 60_000L);

        service.registrar(15L, "session-a");

        assertTrue(service.tieneSesionActiva(15L));
        assertTrue(service.esSesionActiva(15L, "session-a"));
        assertFalse(service.esSesionActiva(15L, "session-b"));

        service.registrar(15L, "session-b");

        assertFalse(service.esSesionActiva(15L, "session-a"));
        assertTrue(service.esSesionActiva(15L, "session-b"));
        service.revocar(15L);
        assertFalse(service.tieneSesionActiva(15L));
    }

    @Test
    void laSesionExpiraPorInactividadYSeRenuevaConActividad() throws InterruptedException {
        ActiveSessionService service = new ActiveSessionService();
        ReflectionTestUtils.setField(service, "expiracionJwtMs", 60_000L);
        ReflectionTestUtils.setField(service, "inactivityTimeoutMs", 120L);

        service.registrar(20L, "session-idle");
        assertTrue(service.esSesionActiva(20L, "session-idle"));

        Thread.sleep(70L);
        service.refrescarActividad(20L, "session-idle");
        Thread.sleep(70L);
        assertTrue(service.esSesionActiva(20L, "session-idle"));

        Thread.sleep(150L);
        assertFalse(service.esSesionActiva(20L, "session-idle"));
        assertFalse(service.tieneSesionActiva(20L));
    }
}
