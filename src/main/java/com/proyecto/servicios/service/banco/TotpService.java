package com.proyecto.servicios.service.banco;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;

@Service
public class TotpService {

    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final String ISSUER = "GestoPago";
    private static final int CODIGO_DIGITOS = 6;
    private static final long PERIODO_SEGUNDOS = 30L;
    private static final int VENTANA_VALIDACION = 1;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Value("${jwt.secret:}")
    private String jwtSecret;

    public String generarSecreto() {
        byte[] bytes = new byte[20];
        SECURE_RANDOM.nextBytes(bytes);
        return codificarBase32(bytes);
    }

    public String generarUri(String correo, String secreto) {
        String etiqueta = codificarUri(ISSUER + ":" + correo);
        return "otpauth://totp/" + etiqueta + "?secret=" + secreto
                + "&issuer=" + codificarUri(ISSUER) + "&algorithm=SHA1&digits=6&period=30";
    }

    public boolean validarCodigo(String secreto, String codigo) {
        if (secreto == null || codigo == null || !codigo.matches("\\d{6}")) {
            return false;
        }
        long periodoActual = Instant.now().getEpochSecond() / PERIODO_SEGUNDOS;
        byte[] codigoIngresado = codigo.getBytes(StandardCharsets.US_ASCII);
        for (long desplazamiento = -VENTANA_VALIDACION; desplazamiento <= VENTANA_VALIDACION; desplazamiento++) {
            byte[] codigoEsperado = generarCodigo(secreto, periodoActual + desplazamiento)
                    .getBytes(StandardCharsets.US_ASCII);
            if (MessageDigest.isEqual(codigoIngresado, codigoEsperado)) {
                return true;
            }
        }
        return false;
    }

    public String cifrarSecreto(String secreto) {
        try {
            byte[] iv = new byte[12];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, claveCifrado(), new GCMParameterSpec(128, iv));
            byte[] cifrado = cipher.doFinal(secreto.getBytes(StandardCharsets.UTF_8));
            ByteBuffer datos = ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado);
            return Base64.getEncoder().encodeToString(datos.array());
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo proteger el secreto de doble factor.", e);
        }
    }

    public String descifrarSecreto(String secretoCifrado) {
        try {
            byte[] datos = Base64.getDecoder().decode(secretoCifrado);
            ByteBuffer buffer = ByteBuffer.wrap(datos);
            byte[] iv = new byte[12];
            buffer.get(iv);
            byte[] cifrado = new byte[buffer.remaining()];
            buffer.get(cifrado);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, claveCifrado(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(cifrado), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo leer el secreto 2FA; verifique que JWT_SECRET no haya cambiado.", e);
        }
    }

    String generarCodigo(String secreto, long periodo) {
        try {
            byte[] clave = decodificarBase32(secreto);
            byte[] contador = ByteBuffer.allocate(Long.BYTES).putLong(periodo).array();
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(clave, "HmacSHA1"));
            byte[] hash = mac.doFinal(contador);
            int offset = hash[hash.length - 1] & 0x0f;
            int truncado = ((hash[offset] & 0x7f) << 24)
                    | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8)
                    | (hash[offset + 3] & 0xff);
            int modulo = (int) Math.pow(10, CODIGO_DIGITOS);
            return String.format(Locale.ROOT, "%06d", truncado % modulo);
        } catch (Exception e) {
            throw new IllegalArgumentException("El secreto de doble factor no es válido.", e);
        }
    }

    private SecretKeySpec claveCifrado() throws Exception {
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        byte[] clave = sha256.digest((jwtSecret + ":totp-encryption").getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(clave, "AES");
    }

    private String codificarUri(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String codificarBase32(byte[] input) {
        StringBuilder output = new StringBuilder((input.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsLeft = 0;
        for (byte value : input) {
            buffer = (buffer << 8) | (value & 0xff);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                output.append(BASE32.charAt((buffer >> (bitsLeft - 5)) & 0x1f));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            output.append(BASE32.charAt((buffer << (5 - bitsLeft)) & 0x1f));
        }
        return output.toString();
    }

    private byte[] decodificarBase32(String input) {
        String value = input.replace("=", "").toUpperCase(Locale.ROOT);
        ByteBuffer output = ByteBuffer.allocate(value.length() * 5 / 8);
        int buffer = 0;
        int bitsLeft = 0;
        for (char character : value.toCharArray()) {
            int index = BASE32.indexOf(character);
            if (index < 0) {
                throw new IllegalArgumentException("Carácter Base32 inválido.");
            }
            buffer = (buffer << 5) | index;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                output.put((byte) ((buffer >> (bitsLeft - 8)) & 0xff));
                bitsLeft -= 8;
            }
        }
        byte[] result = new byte[output.position()];
        output.flip();
        output.get(result);
        return result;
    }
}
