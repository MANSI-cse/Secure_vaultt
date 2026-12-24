package com.securevault;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class SecureVaultCrypto {
    private static final int IV_LENGTH = 16;
    private static final int KEY_LENGTH = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecureVaultCrypto() {}

    public static String encrypt(String plaintext, String secret) throws GeneralSecurityException {
        byte[] iv = new byte[IV_LENGTH];
        RANDOM.nextBytes(iv);

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, keySpec(secret), new IvParameterSpec(iv));
        byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        return toHex(iv) + ":" + toHex(ciphertext);
    }

    public static String decrypt(String payload, String secret) throws GeneralSecurityException {
        int separator = payload.indexOf(':');
        if (separator <= 0 || separator != payload.lastIndexOf(':')) {
            throw new IllegalArgumentException("Payload must be in IV:ciphertext format");
        }

        byte[] iv = fromHex(payload.substring(0, separator));
        byte[] ciphertext = fromHex(payload.substring(separator + 1));
        if (iv.length != IV_LENGTH || ciphertext.length == 0 || ciphertext.length % IV_LENGTH != 0) {
            throw new IllegalArgumentException("Payload contains an invalid IV or ciphertext");
        }

        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, keySpec(secret), new IvParameterSpec(iv));
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }

    private static SecretKeySpec keySpec(String secret) {
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        if (key.length != KEY_LENGTH) {
            throw new IllegalArgumentException("AES secret must be exactly 32 UTF-8 bytes");
        }
        return new SecretKeySpec(key, "AES");
    }

    private static String toHex(byte[] bytes) {
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            hex.append(Character.forDigit((value >>> 4) & 0x0f, 16));
            hex.append(Character.forDigit(value & 0x0f, 16));
        }
        return hex.toString();
    }

    private static byte[] fromHex(String hex) {
        if (hex.isEmpty() || hex.length() % 2 != 0) {
            throw new IllegalArgumentException("Hex values must contain complete bytes");
        }

        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            int high = Character.digit(hex.charAt(i * 2), 16);
            int low = Character.digit(hex.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) {
                throw new IllegalArgumentException("Payload contains invalid hexadecimal data");
            }
            bytes[i] = (byte) ((high << 4) | low);
        }
        return bytes;
    }
}
