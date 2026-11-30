package com.proyecto.servicios.service.banco;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class ActiveSessionService {

    private static final String REDIS_PREFIX = "auth:session:";
    private final Map<Long, ActiveSession> sesionesLocales = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    @Value("${jwt.expiration-ms:86400000}")
    private long expiracionJwtMs;

    @Value("${app.session.inactivity-timeout-ms:180000}")
    private long inactivityTimeoutMs = 180_000L;

    private long obtenerTtlSesionMs() {
        if (inactivityTimeoutMs > 0 && expiracionJwtMs > 0) {
            return Math.min(inactivityTimeoutMs, expiracionJwtMs);
        }
        return inactivityTimeoutMs > 0 ? inactivityTimeoutMs : expiracionJwtMs;
    }

    public boolean tieneSesionActiva(Long usuarioId) {
        if (redisTemplate != null) {
            try {
                if (redisTemplate.opsForValue().get(clave(usuarioId)) != null) {
                    return true;
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo consultar la sesión activa en Redis; se usará la caché local: {}", e.getMessage());
            }
        }
        ActiveSession session = sesionesLocales.get(usuarioId);
        if (session == null) return false;
        if (session.expiraEnMs() <= System.currentTimeMillis()) {
            sesionesLocales.remove(usuarioId, session);
            return false;
        }
        return true;
    }

    public boolean esSesionActiva(Long usuarioId, String idSesion) {
        if (usuarioId == null || idSesion == null || idSesion.isBlank()) return false;
        if (redisTemplate != null) {
            try {
                String redisSession = redisTemplate.opsForValue().get(clave(usuarioId));
                if (redisSession != null) {
                    return idSesion.equals(redisSession);
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo validar la sesión JWT en Redis; se usará la caché local: {}", e.getMessage());
            }
        }
        ActiveSession session = sesionesLocales.get(usuarioId);
        if (session == null) return false;
        if (session.expiraEnMs() <= System.currentTimeMillis()) {
            sesionesLocales.remove(usuarioId, session);
            return false;
        }
        return idSesion.equals(session.idSesion());
    }

    public void refrescarActividad(Long usuarioId, String idSesion) {
        if (usuarioId == null || idSesion == null || idSesion.isBlank()) return;
        long ttlMs = obtenerTtlSesionMs();
        long expiraEnMs = System.currentTimeMillis() + ttlMs;
        sesionesLocales.computeIfPresent(usuarioId, (k, existing) ->
                idSesion.equals(existing.idSesion()) ? new ActiveSession(idSesion, expiraEnMs) : existing);
        if (redisTemplate != null) {
            try {
                String redisSession = redisTemplate.opsForValue().get(clave(usuarioId));
                if (idSesion.equals(redisSession)) {
                    redisTemplate.expire(clave(usuarioId), ttlMs, TimeUnit.MILLISECONDS);
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo renovar el TTL de sesión en Redis: {}", e.getMessage());
            }
        }
    }

    public void registrar(Long usuarioId, String idSesion) {
        long ttlMs = obtenerTtlSesionMs();
        long expiraEnMs = System.currentTimeMillis() + ttlMs;
        sesionesLocales.put(usuarioId, new ActiveSession(idSesion, expiraEnMs));
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(
                        clave(usuarioId), idSesion, ttlMs, TimeUnit.MILLISECONDS);
            } catch (RuntimeException e) {
                log.warn("No se pudo guardar la sesión en Redis; se usará la caché local: {}", e.getMessage());
            }
        }
    }

    public void revocar(Long usuarioId) {
        sesionesLocales.remove(usuarioId);
        if (redisTemplate != null) {
            try {
                redisTemplate.delete(clave(usuarioId));
            } catch (RuntimeException e) {
                log.warn("No se pudo revocar la sesión en Redis: {}", e.getMessage());
            }
        }
    }

    private String clave(Long usuarioId) {
        return REDIS_PREFIX + usuarioId;
    }

    private record ActiveSession(String idSesion, long expiraEnMs) {
    }
}
