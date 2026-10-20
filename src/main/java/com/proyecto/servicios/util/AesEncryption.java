package com.proyecto.servicios.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Slf4j
@Component
public class AesEncryption {

    private static final String ALGORITHM = "AES/CBC/PKCS5Padding";
    private static final String KEY_SPEC = "AES";

    /**
     * Cifra una cadena de texto en claro utilizando el algoritmo AES en modo CBC con padding PKCS5Padding.
     *
     * @param plainText Texto que se desea cifrar
     * @param base64Key Llave secreta en formato Base64 (o texto crudo de 16/24/32 bytes)
     * @param base64Iv  Vector de inicialización en formato Base64 (o texto crudo de 16 bytes)
     * @return Cadena cifrada codificada en Base64
     */
    public static String encrypt(String plainText, String base64Key, String base64Iv) throws Exception {
        if (plainText == null) {
            return null;
        }
        byte[] keyBytes = parseKeyOrIv(base64Key, 16);
        byte[] ivBytes = parseKeyOrIv(base64Iv, 16);

        SecretKeySpec secretKeySpec = new SecretKeySpec(keyBytes, KEY_SPEC);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(ivBytes);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, secretKeySpec, ivParameterSpec);

        byte[] encryptedBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(encryptedBytes);
    }

    /**
     * Descifra una cadena cifrada en Base64 utilizando AES en modo CBC con PKCS5Padding.
     *
     * @param cipherText Texto cifrado codificado en Base64
     * @param base64Key  Llave secreta en formato Base64 (o texto crudo de 16/24/32 bytes)
     * @param base64Iv   Vector de inicialización en formato Base64 (o texto crudo de 16 bytes)
     * @return Texto plano original en UTF-8
     */
    public static String decrypt(String cipherText, String base64Key, String base64Iv) throws Exception {
        if (cipherText == null) {
            return null;
        }
        byte[] keyBytes = parseKeyOrIv(base64Key, 16);
        byte[] ivBytes = parseKeyOrIv(base64Iv, 16);

        SecretKeySpec secretKeySpec = new SecretKeySpec(keyBytes, KEY_SPEC);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(ivBytes);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, secretKeySpec, ivParameterSpec);

        byte[] decodedBytes = Base64.getDecoder().decode(cipherText.trim());
        byte[] decryptedBytes = cipher.doFinal(decodedBytes);
        return new String(decryptedBytes, StandardCharsets.UTF_8);
    }

    /**
     * Decodifica una llave o IV desde formato Base64; si falla o no es Base64, interpreta los bytes directos.
     */
    private static byte[] parseKeyOrIv(String input, int defaultLength) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("La llave o el vector de inicialización (IV) no pueden ser nulos ni vacíos.");
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(input.trim());
            if (decoded.length == 16 || decoded.length == 24 || decoded.length == 32) {
                return decoded;
            }
        } catch (IllegalArgumentException ignored) {
            // No es Base64 estándar, continuar a fallback
        }

        byte[] raw = input.trim().getBytes(StandardCharsets.UTF_8);
        if (raw.length == 16 || raw.length == 24 || raw.length == 32) {
            return raw;
        }

        byte[] result = new byte[defaultLength];
        System.arraycopy(raw, 0, result, 0, Math.min(raw.length, defaultLength));
        return result;
    }
}
