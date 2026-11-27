package com.proyecto.servicios.config.security;

import com.proyecto.servicios.entity.banco.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
public class JwtService {

    @Value("${jwt.secret:}")
    private String jwtSecret;

    @Value("${jwt.expiration-ms:86400000}") // 24 horas
    private long jwtExpirationMs;

    @PostConstruct
    void validarConfiguracion() {
        if (jwtSecret == null || jwtSecret.length() < 64 || jwtSecret.startsWith("REPLACE_WITH_")) {
            throw new IllegalStateException("JWT_SECRET debe configurarse con al menos 64 caracteres aleatorios.");
        }
        if (jwtExpirationMs <= 0) {
            throw new IllegalStateException("JWT_EXPIRATION_MS debe ser mayor que cero.");
        }
    }

    private SecretKey getSigningKey() {
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generarToken(Usuario usuario) {
        String sessionId = UUID.randomUUID().toString();
        Map<String, Object> claims = new HashMap<>();
        claims.put("usuarioId", usuario.getId());
        claims.put("clienteId", usuario.getCliente() != null ? usuario.getCliente().getId() : null);
        claims.put("jti", sessionId);

        Date ahora = new Date();
        Date fechaExpiracion = new Date(ahora.getTime() + jwtExpirationMs);

        return Jwts.builder()
                .claims(claims)
                .id(sessionId)
                .subject(usuario.getCorreo())
                .issuedAt(ahora)
                .expiration(fechaExpiracion)
                .signWith(getSigningKey())
                .compact();
    }

    public String obtenerCorreoDesdeToken(String token) {
        return obtenerClaims(token).getSubject();
    }

    public String obtenerIdSesionDesdeToken(String token) {
        Claims claims = obtenerClaims(token);
        String id = claims.getId();
        if (id == null) {
            Object jti = claims.get("jti");
            id = jti != null ? jti.toString() : null;
        }
        return id;
    }

    public Long obtenerUsuarioIdDesdeToken(String token) {
        Object usuarioId = obtenerClaims(token).get("usuarioId");
        if (usuarioId instanceof Number number) {
            return number.longValue();
        }
        return usuarioId != null ? Long.valueOf(usuarioId.toString()) : null;
    }

    public boolean validarToken(String token) {
        try {
            Claims claims = obtenerClaims(token);
            boolean expirado = claims.getExpiration().before(new Date());
            return !expirado;
        } catch (Exception e) {
            log.error("Token JWT inválido o expirado: {}", e.getMessage());
            return false;
        }
    }

    private Claims obtenerClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getJwtExpirationMs() {
        return jwtExpirationMs;
    }
}
