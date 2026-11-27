package com.proyecto.servicios.service.banco;

import com.proyecto.servicios.exception.banco.CredencialesInvalidasException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class TwoFactorChallengeService {

    public static final int MAX_INTENTOS = 5;
    private static final String REDIS_PREFIX = "auth:2fa:challenge:";
    private static final long EXPIRACION_SEGUNDOS = 300L;
    private final Map<String, PendingChallenge> cacheLocal = new ConcurrentHashMap<>();
    private final Map<String, Integer> intentosLocales = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    public String crear(Long usuarioId, String secreto) {
        long ahora = Instant.now().getEpochSecond();
        cacheLocal.entrySet().removeIf(entry -> entry.getValue().expiraEnEpoch() < ahora);
        intentosLocales.keySet().removeIf(id -> !cacheLocal.containsKey(id));
        String challengeId = UUID.randomUUID().toString();
        PendingChallenge challenge = new PendingChallenge(
                usuarioId, secreto, Instant.now().plusSeconds(EXPIRACION_SEGUNDOS).getEpochSecond());
        cacheLocal.put(challengeId, challenge);

        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(
                        REDIS_PREFIX + challengeId, serializar(challenge), EXPIRACION_SEGUNDOS, TimeUnit.SECONDS);
            } catch (RuntimeException e) {
                log.warn("No se pudo guardar el reto 2FA en Redis; se usará la caché local: {}", e.getMessage());
            }
        }
        return challengeId;
    }

    public PendingChallenge obtener(String challengeId) {
        if (challengeId == null || challengeId.isBlank()) {
            throw retoInvalido();
        }

        PendingChallenge challenge = null;
        if (redisTemplate != null) {
            try {
                String valor = redisTemplate.opsForValue().get(REDIS_PREFIX + challengeId);
                if (valor != null) {
                    challenge = deserializar(valor);
                }
            } catch (RuntimeException e) {
                log.warn("No se pudo consultar el reto 2FA en Redis; se revisará la caché local: {}", e.getMessage());
            }
        }
        if (challenge == null) {
            challenge = cacheLocal.get(challengeId);
        }
        if (challenge == null || challenge.expiraEnEpoch() < Instant.now().getEpochSecond()) {
            consumir(challengeId);
            throw retoInvalido();
        }
        int intentos = intentosLocales.getOrDefault(challengeId, 0);
        if (redisTemplate != null) {
            try {
                String valor = redisTemplate.opsForValue().get(REDIS_PREFIX + challengeId + ":attempts");
                if (valor != null) {
                    intentos = Math.max(intentos, Integer.parseInt(valor));
                }
            } catch (RuntimeException e) {
                log.warn("No se pudieron leer intentos 2FA desde Redis: {}", e.getMessage());
            }
        }
        if (intentos >= MAX_INTENTOS) {
            consumir(challengeId);
            throw retoInvalido();
        }
        return challenge;
    }

    public void marcarVerificado(String challengeId) {
        PendingChallenge challenge = obtener(challengeId);
        PendingChallenge verificado = new PendingChallenge(
                challenge.usuarioId(), challenge.secreto(), challenge.expiraEnEpoch(), true);
        cacheLocal.put(challengeId, verificado);
        if (redisTemplate != null) {
            try {
                long segundosRestantes = Math.max(
                        1, verificado.expiraEnEpoch() - Instant.now().getEpochSecond());
                redisTemplate.opsForValue().set(
                        REDIS_PREFIX + challengeId, serializar(verificado), segundosRestantes, TimeUnit.SECONDS);
            } catch (RuntimeException e) {
                log.warn("No se pudo actualizar el estado del reto 2FA en Redis: {}", e.getMessage());
            }
        }
    }

    public int registrarIntentoFallido(String challengeId) {
        int intentos = intentosLocales.merge(challengeId, 1, Integer::sum);
        if (redisTemplate != null) {
            try {
                Long redisIntentos = redisTemplate.opsForValue().increment(REDIS_PREFIX + challengeId + ":attempts");
                redisTemplate.expire(REDIS_PREFIX + challengeId + ":attempts", EXPIRACION_SEGUNDOS, TimeUnit.SECONDS);
                if (redisIntentos != null) {
                    intentos = Math.max(intentos, redisIntentos.intValue());
                }
            } catch (RuntimeException e) {
                log.warn("No se pudieron contar intentos 2FA en Redis; se usará el contador local: {}", e.getMessage());
            }
        }
        return intentos;
    }

    public void consumir(String challengeId) {
        cacheLocal.remove(challengeId);
        intentosLocales.remove(challengeId);
        if (redisTemplate != null && challengeId != null) {
            try {
                redisTemplate.delete(REDIS_PREFIX + challengeId);
                redisTemplate.delete(REDIS_PREFIX + challengeId + ":attempts");
            } catch (RuntimeException e) {
                log.warn("No se pudo eliminar el reto 2FA de Redis: {}", e.getMessage());
            }
        }
    }

    private String serializar(PendingChallenge challenge) {
        String secretoCodificado = Base64.getEncoder().encodeToString(
                challenge.secreto().getBytes(StandardCharsets.UTF_8));
        return challenge.usuarioId() + "|" + challenge.expiraEnEpoch() + "|" + secretoCodificado
                + "|" + challenge.verificado();
    }

    private PendingChallenge deserializar(String value) {
        try {
            String[] partes = value.split("\\|", 4);
            return new PendingChallenge(
                    Long.parseLong(partes[0]),
                    new String(Base64.getDecoder().decode(partes[2]), StandardCharsets.UTF_8),
                    Long.parseLong(partes[1]),
                    partes.length > 3 && Boolean.parseBoolean(partes[3]));
        } catch (RuntimeException e) {
            throw retoInvalido();
        }
    }

    private CredencialesInvalidasException retoInvalido() {
        return new CredencialesInvalidasException("El reto de autenticación expiró o no es válido. Inicie sesión nuevamente.");
    }

    public record PendingChallenge(Long usuarioId, String secreto, long expiraEnEpoch, boolean verificado) {
        public PendingChallenge(Long usuarioId, String secreto, long expiraEnEpoch) {
            this(usuarioId, secreto, expiraEnEpoch, false);
        }
    }
}
