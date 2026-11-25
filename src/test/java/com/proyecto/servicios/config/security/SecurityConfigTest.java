package com.proyecto.servicios.config.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SecurityConfigTest {

    @Test
    void allowsLocalFlutterOriginsOnAnyPortAndKeepsOtherOriginsExplicit() {
        var source = new SecurityConfig().corsConfigurationSource(
                "https://pwa.example.com");
        var request = new MockHttpServletRequest("OPTIONS", "/auth/login");
        CorsConfiguration cors = source.getCorsConfiguration(request);

        assertEquals("http://localhost:56920",
                cors.checkOrigin("http://localhost:56920"));
        assertEquals("http://127.0.0.1:3000",
                cors.checkOrigin("http://127.0.0.1:3000"));
        assertEquals("https://pwa.example.com",
                cors.checkOrigin("https://pwa.example.com"));
        assertNull(cors.checkOrigin("http://example.com:56920"));
    }
}
