package com.securevault.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.securevault.dto.ApiException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class CryptoService {
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 16;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final java.util.regex.Pattern PAYLOAD = java.util.regex.Pattern.compile(
            "^[0-9a-fA-F]{24}:[0-9a-fA-F]{32}:(?:[0-9a-fA-F]{2})*$");
    private final String secret;

    public CryptoService(@Value("${securevault.aes-secret}") String secret) {
        if (secret == null || secret.isEmpty()) {
            throw new IllegalArgumentException("AES_SECRET is required");
        }
        this.secret = secret;
    }

    public String encrypt(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Text to encrypt must be a string");
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
            int cipherLength = encrypted.length - TAG_LENGTH;
            return HexFormat.of().formatHex(iv) + ":"
                    + HexFormat.of().formatHex(encrypted, cipherLength, encrypted.length) + ":"
                    + HexFormat.of().formatHex(encrypted, 0, cipherLength);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Encryption failed", exception);
        }
    }

    public String decrypt(String payload) {
        if (payload == null || !PAYLOAD.matcher(payload).matches()) {
            throw new IllegalArgumentException("Encrypted data must contain a 12-byte IV, 16-byte tag, and valid ciphertext");
        }
        String[] parts = payload.split(":", -1);
        try {
            byte[] iv = HexFormat.of().parseHex(parts[0]);
            byte[] tag = HexFormat.of().parseHex(parts[1]);
            byte[] ciphertext = HexFormat.of().parseHex(parts[2]);
            byte[] authenticatedCiphertext = new byte[ciphertext.length + tag.length];
            System.arraycopy(ciphertext, 0, authenticatedCiphertext, 0, ciphertext.length);
            System.arraycopy(tag, 0, authenticatedCiphertext, ciphertext.length, tag.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(authenticatedCiphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException exception) {
            throw new IllegalArgumentException("Authenticated decryption failed", exception);
        }
    }

    private byte[] key() {
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        if (key.length != 32) {
            throw new IllegalArgumentException("AES_SECRET must be exactly 32 UTF-8 bytes");
        }
        return key;
    }

    public String qrDataUrl(String text) {
        try {
            var hints = Map.<EncodeHintType, Object>of(
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN, 4);
            var matrix = new MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, 200, 200, hints);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", output);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (Exception exception) {
            throw new IllegalStateException("Could not generate QR code", exception);
        }
    }
}
