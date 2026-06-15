package com.ebg.Security_Gateway.util;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public class AESUtil {
    private static final String ALGORITHM = "AES/ECB/PKCS5Padding";

    public static String encrypt(String plainText, String secretKey) throws Exception {
        byte[] keyBytes = Base64.getDecoder().decode(secretKey);

        if (keyBytes.length != 32) {
            throw new IllegalArgumentException("AES key must be exactly 32 bytes (256-bit).");
        }

        SecretKeySpec key = new SecretKeySpec(keyBytes, "AES");
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] encryptedBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(encryptedBytes);
    }

    public static String decrypt(String encryptedText, String secretKey) throws Exception {
        byte[] keyBytes = Base64.getDecoder().decode(secretKey);

        if (keyBytes.length != 32) {
            throw new IllegalArgumentException("AES key must be exactly 32 bytes (256-bit).");
        }

        SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, keySpec);
        byte[] decodedValue = Base64.getDecoder().decode(encryptedText);
        byte[] decryptedBytes = cipher.doFinal(decodedValue);
        return new String(decryptedBytes, StandardCharsets.UTF_8);
    }
}
