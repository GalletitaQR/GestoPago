package com.proyecto.servicios.util;

import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Component
public class AesEncryption {

    private static final String ALGORITHM = "AES/CBC/PKCS5Padding";
    private static final String KEY_SPEC = "AES";
    private static final int AES_KEY_LENGTH = 32;
    private static final int AES_IV_LENGTH = 16;

    public static String encrypt(String plainText, String base64Key, String base64Iv) throws Exception {
        if (plainText == null) {
            return null;
        }
        byte[] keyBytes = parseBase64Value(base64Key, AES_KEY_LENGTH, "AES key");
        byte[] ivBytes = parseBase64Value(base64Iv, AES_IV_LENGTH, "AES IV");

        SecretKeySpec secretKeySpec = new SecretKeySpec(keyBytes, KEY_SPEC);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(ivBytes);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, secretKeySpec, ivParameterSpec);

        byte[] encryptedBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(encryptedBytes);
    }

    public static String decrypt(String cipherText, String base64Key, String base64Iv) throws Exception {
        if (cipherText == null) {
            return null;
        }
        byte[] keyBytes = parseBase64Value(base64Key, AES_KEY_LENGTH, "AES key");
        byte[] ivBytes = parseBase64Value(base64Iv, AES_IV_LENGTH, "AES IV");

        SecretKeySpec secretKeySpec = new SecretKeySpec(keyBytes, KEY_SPEC);
        IvParameterSpec ivParameterSpec = new IvParameterSpec(ivBytes);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, secretKeySpec, ivParameterSpec);

        byte[] decodedBytes = Base64.getDecoder().decode(cipherText.trim());
        byte[] decryptedBytes = cipher.doFinal(decodedBytes);
        return new String(decryptedBytes, StandardCharsets.UTF_8);
    }

    private static byte[] parseBase64Value(String input, int expectedLength, String name) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException(name + " must be configured as Base64.");
        }

        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(input.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(name + " is not valid Base64.", e);
        }

        if (decoded.length != expectedLength) {
            throw new IllegalArgumentException(name + " must decode to exactly " + expectedLength + " bytes.");
        }
        return decoded;
    }
}
