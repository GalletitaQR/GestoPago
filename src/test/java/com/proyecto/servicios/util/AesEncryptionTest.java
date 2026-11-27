package com.proyecto.servicios.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Pruebas Unitarias - AesEncryption (AES/CBC/PKCS5Padding)")
class AesEncryptionTest {

    private final String base64Key = Base64.getEncoder().encodeToString("12345678901234567890123456789012".getBytes(StandardCharsets.UTF_8));
    private final String base64Iv = Base64.getEncoder().encodeToString("abcdefghijklmnop".getBytes(StandardCharsets.UTF_8));

    @Test
    @DisplayName("Debe cifrar y descifrar una cadena de texto correctamente manteniendo la integridad")
    void testEncryptAndDecryptSuccess() throws Exception {
        String original = "idProducto=123|idServicio=456|monto=100.00|telefono=5512345678";

        String encrypted = AesEncryption.encrypt(original, base64Key, base64Iv);
        assertNotNull(encrypted);
        assertNotEquals(original, encrypted);

        String decrypted = AesEncryption.decrypt(encrypted, base64Key, base64Iv);
        assertEquals(original, decrypted);
    }

    @Test
    @DisplayName("Debe retornar null cuando el texto de entrada es null")
    void testNullInputs() throws Exception {
        assertNull(AesEncryption.encrypt(null, base64Key, base64Iv));
        assertNull(AesEncryption.decrypt(null, base64Key, base64Iv));
    }

    @Test
    @DisplayName("Debe lanzar excepción si la llave o IV son nulos o vacíos")
    void testInvalidKeyOrIvThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> AesEncryption.encrypt("prueba", null, base64Iv));
        assertThrows(IllegalArgumentException.class, () -> AesEncryption.encrypt("prueba", base64Key, ""));
    }

    @Test
    @DisplayName("Debe soportar llaves de 256 bits (32 bytes)")
    void test256BitKeySupport() throws Exception {
        String key32 = Base64.getEncoder().encodeToString("12345678901234567890123456789012".getBytes(StandardCharsets.UTF_8));
        String text = "TransaccionGestoPagoSegura2026";

        String encrypted = AesEncryption.encrypt(text, key32, base64Iv);
        String decrypted = AesEncryption.decrypt(encrypted, key32, base64Iv);

        assertEquals(text, decrypted);
    }

    @Test
    @DisplayName("Debe rechazar llaves raw y tamaños no válidos en lugar de completarlos")
    void testRejectsRawOrWrongSizedKeyAndIv() {
        assertThrows(IllegalArgumentException.class,
                () -> AesEncryption.encrypt("prueba", "12345678901234567890123456789012", base64Iv));
        assertThrows(IllegalArgumentException.class,
                () -> AesEncryption.encrypt("prueba", base64Key, Base64.getEncoder().encodeToString("short".getBytes(StandardCharsets.UTF_8))));
    }
}
