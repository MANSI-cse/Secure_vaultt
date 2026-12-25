package com.securevault;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

public final class SecureVaultCrypto {
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 16;
    private static final int KEY_LENGTH = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecureVaultCrypto() {}

    public static String encrypt(String plaintext, String secret) throws GeneralSecurityException {
        byte[] iv = new byte[IV_LENGTH];
        RANDOM.nextBytes(iv);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, keySpec(secret), new javax.crypto.spec.GCMParameterSpec(128, iv));
        byte[] ciphertextAndTag = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        int ciphertextLength = ciphertextAndTag.length - TAG_LENGTH;
        byte[] ciphertext = java.util.Arrays.copyOf(ciphertextAndTag, ciphertextLength);
        byte[] tag = java.util.Arrays.copyOfRange(ciphertextAndTag, ciphertextLength, ciphertextAndTag.length);
        return toHex(iv) + ":" + toHex(tag) + ":" + toHex(ciphertext);
    }

    public static String decrypt(String payload, String secret) throws GeneralSecurityException {
        String[] parts = payload.split(":", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("Payload must be in IV:tag:ciphertext format");
        }

        byte[] iv = fromHex(parts[0]);
        byte[] tag = fromHex(parts[1]);
        byte[] ciphertext = parts[2].isEmpty() ? new byte[0] : fromHex(parts[2]);
        if (iv.length != IV_LENGTH || tag.length != TAG_LENGTH) {
            throw new IllegalArgumentException("Payload contains an invalid IV or authentication tag");
        }

        byte[] ciphertextAndTag = new byte[ciphertext.length + tag.length];
        System.arraycopy(ciphertext, 0, ciphertextAndTag, 0, ciphertext.length);
        System.arraycopy(tag, 0, ciphertextAndTag, ciphertext.length, tag.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, keySpec(secret), new javax.crypto.spec.GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(ciphertextAndTag), StandardCharsets.UTF_8);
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
