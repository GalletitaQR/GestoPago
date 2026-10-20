package com.proyecto.servicios.service;

import com.proyecto.servicios.exception.banco.ReglaNegocioException;
import com.proyecto.servicios.model.gestopago.PinSolicitadoResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class PinAutorizacionService {

    private static final String REDIS_PREFIX_PIN = "2fa:pin:";
    private static final long EXPIRACION_SEGUNDOS = 300L; // 5 minutos
    private final SecureRandom secureRandom = new SecureRandom();

    // Fallback en memoria si Redis no estuviese disponible
    private final Map<String, MemoriaPin> memoriaCache = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    private static class MemoriaPin {
        final String pin;
        final Instant expiraEn;

        MemoriaPin(String pin, Instant expiraEn) {
            this.pin = pin;
            this.expiraEn = expiraEn;
        }

        boolean haExpirado() {
            return Instant.now().isAfter(expiraEn);
        }
    }

    /**
     * Genera un código PIN de 6 dígitos, lo almacena temporalmente y lo envía por correo al usuario.
     */
    public PinSolicitadoResponseDto generarYEnviarPin(String correo, BigDecimal monto, String concepto) {
        if (correo == null || correo.isBlank()) {
            throw new ReglaNegocioException("El correo electrónico es requerido para enviar el PIN de autorización.");
        }

        String correoNormalizado = correo.trim().toLowerCase();
        int codigoGenerado = 100000 + secureRandom.nextInt(900000);
        String pin = String.valueOf(codigoGenerado);

        // 1. Guardar en Redis si está disponible
        boolean guardadoEnRedis = false;
        if (redisTemplate != null) {
            try {
                String redisKey = REDIS_PREFIX_PIN + correoNormalizado;
                redisTemplate.opsForValue().set(redisKey, pin, EXPIRACION_SEGUNDOS, TimeUnit.SECONDS);
                guardadoEnRedis = true;
                log.info("PIN 2FA almacenado en Redis para {}", correoNormalizado);
            } catch (Exception e) {
                log.warn("No se pudo almacenar el PIN en Redis, usando caché en memoria: {}", e.getMessage());
            }
        }

        // 2. Guardar en memoria local como respaldo
        memoriaCache.put(correoNormalizado, new MemoriaPin(pin, Instant.now().plusSeconds(EXPIRACION_SEGUNDOS)));

        // 3. Enviar correo electrónico
        enviarCorreoPin(correoNormalizado, pin, monto, concepto);

        return PinSolicitadoResponseDto.builder()
                .correoDestino(enmascararCorreo(correoNormalizado))
                .expiraEnSegundos((int) EXPIRACION_SEGUNDOS)
                .mensaje("Código PIN de autorización (2FA) enviado a su correo electrónico. Válido por 5 minutos.")
                .build();
    }

    /**
     * Valida el PIN ingresado por el usuario. Si es correcto, lo invalida para evitar su reutilización.
     */
    public void validarPin(String correo, String pinIngresado) {
        if (correo == null || correo.isBlank()) {
            throw new ReglaNegocioException("El correo del usuario es requerido para validar el PIN.");
        }
        if (pinIngresado == null || pinIngresado.isBlank()) {
            throw new ReglaNegocioException("Debe ingresar el PIN de autorización (2FA) enviado a su correo.");
        }

        String correoNormalizado = correo.trim().toLowerCase();
        String pinLimpio = pinIngresado.trim();
        String pinGuardado = null;

        // 1. Intentar leer de Redis
        if (redisTemplate != null) {
            try {
                String redisKey = REDIS_PREFIX_PIN + correoNormalizado;
                Object valor = redisTemplate.opsForValue().get(redisKey);
                if (valor != null) {
                    pinGuardado = valor.toString();
                }
            } catch (Exception e) {
                log.warn("Fallo al consultar PIN en Redis: {}", e.getMessage());
            }
        }

        // 2. Si no se encontró en Redis, verificar en memoria local
        if (pinGuardado == null) {
            MemoriaPin memoriaPin = memoriaCache.get(correoNormalizado);
            if (memoriaPin != null) {
                if (memoriaPin.haExpirado()) {
                    memoriaCache.remove(correoNormalizado);
                    throw new ReglaNegocioException("El PIN de autorización ha expirado. Por favor solicite un nuevo código.");
                }
                pinGuardado = memoriaPin.pin;
            }
        }

        if (pinGuardado == null) {
            throw new ReglaNegocioException("El PIN de autorización ha expirado o no ha sido solicitado. Por favor solicite un nuevo PIN.");
        }

        if (!pinGuardado.equals(pinLimpio)) {
            log.warn("PIN incorrecto ingresado para {}", correoNormalizado);
            throw new ReglaNegocioException("El PIN de autorización ingresado es incorrecto.");
        }

        // Invalidar el PIN usado (un solo uso)
        removerPin(correoNormalizado);
        log.info("PIN 2FA validado y consumido exitosamente para {}", correoNormalizado);
    }

    private void removerPin(String correoNormalizado) {
        if (redisTemplate != null) {
            try {
                redisTemplate.delete(REDIS_PREFIX_PIN + correoNormalizado);
            } catch (Exception ignored) {
            }
        }
        memoriaCache.remove(correoNormalizado);
    }

    private void enviarCorreoPin(String correo, String pin, BigDecimal monto, String concepto) {
        String asunto = "Código de Autorización PIN (2FA) - Operación Bancaria";
        String detalleMonto = (monto != null) ? " por un importe de $" + monto : "";
        String detalleConcepto = (concepto != null && !concepto.isBlank()) ? " (" + concepto + ")" : "";

        String texto = String.format(
                "Estimado cliente,\n\n" +
                "Ha solicitado una autorización para una operación bancaria%s%s.\n\n" +
                "Su código PIN de confirmación es:\n" +
                "***********************\n" +
                "       %s\n" +
                "***********************\n\n" +
                "Este código es confidencial, de un solo uso y expirará en 5 minutos.\n" +
                "Si no reconoce esta operación, por favor contacte a su banco de inmediato.",
                detalleMonto, detalleConcepto, pin
        );

        if (mailSender != null) {
            try {
                SimpleMailMessage mensaje = new SimpleMailMessage();
                mensaje.setTo(correo);
                mensaje.setSubject(asunto);
                mensaje.setText(texto);
                mailSender.send(mensaje);
                log.info("Correo con PIN 2FA enviado exitosamente a {}", correo);
                return;
            } catch (Exception e) {
                log.warn("No se pudo enviar el correo mediante JavaMailSender: {}. Registrando en log para desarrollo.", e.getMessage());
            }
        } else {
            log.warn("JavaMailSender no configurado. Registrando código PIN en log (Modo Desarrollo/Fallback).");
        }

        // Log seguro para desarrollo cuando no hay servidor SMTP
        log.info(">>> [PIN 2FA DEV] Código de seguridad para {} es: {} <<<", correo, pin);
    }

    private String enmascararCorreo(String correo) {
        if (correo == null || !correo.contains("@")) {
            return correo;
        }
        int atIndex = correo.indexOf('@');
        String usuario = correo.substring(0, atIndex);
        String dominio = correo.substring(atIndex);
        if (usuario.length() <= 2) {
            return "**" + dominio;
        }
        return usuario.charAt(0) + "****" + usuario.charAt(usuario.length() - 1) + dominio;
    }
}
