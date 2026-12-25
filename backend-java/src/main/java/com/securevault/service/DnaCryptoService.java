package com.securevault.service;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.bouncycastle.crypto.generators.SCrypt;
import org.springframework.stereotype.Service;

@Service
public class DnaCryptoService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final byte[] DNA = {'A', 'C', 'G', 'T'};

    public String encode(String message, String password) {
        if (message == null) {
            throw new IllegalArgumentException("Message must be text");
        }
        byte[] salt = new byte[16];
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(salt);
        RANDOM.nextBytes(nonce);
        byte[] key = deriveKey(password, salt);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            byte[] encrypted = cipher.doFinal(message.getBytes(StandardCharsets.UTF_8));
            ByteArrayOutputStream payload = new ByteArrayOutputStream();
            payload.writeBytes(salt);
            payload.writeBytes(nonce);
            payload.writeBytes(encrypted);
            return toDna(payload.toByteArray());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not encrypt DNA payload", exception);
        }
    }

    public String decode(String sequence, String password) {
        if (sequence == null) {
            throw new IllegalArgumentException("DNA sequence must be text");
        }
        byte[] data = fromDna(sequence.trim().toUpperCase(java.util.Locale.ROOT));
        if (data.length < 44) {
            throw new IllegalArgumentException("DNA sequence is incomplete");
        }
        byte[] salt = java.util.Arrays.copyOfRange(data, 0, 16);
        byte[] nonce = java.util.Arrays.copyOfRange(data, 16, 28);
        byte[] encrypted = java.util.Arrays.copyOfRange(data, 28, data.length);
        byte[] key = deriveKey(password, salt);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            byte[] plain = cipher.doFinal(encrypted);
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(plain)).toString();
        } catch (AEADBadTagException exception) {
            throw new IllegalArgumentException("Wrong password or altered sequence", exception);
        } catch (CharacterCodingException exception) {
            throw new IllegalArgumentException("DNA sequence does not encode valid UTF-8 text", exception);
        } catch (GeneralSecurityException exception) {
            throw new IllegalArgumentException("Wrong password or altered sequence", exception);
        }
    }

    private static byte[] deriveKey(String password, byte[] salt) {
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters");
        }
        return SCrypt.generate(password.getBytes(StandardCharsets.UTF_8), salt, 1 << 14, 8, 1, 32);
    }

    private static String toDna(byte[] bytes) {
        StringBuilder sequence = new StringBuilder(bytes.length * 4);
        for (byte value : bytes) {
            int unsigned = Byte.toUnsignedInt(value);
            for (int shift = 6; shift >= 0; shift -= 2) {
                sequence.append((char) DNA[(unsigned >> shift) & 0x03]);
            }
        }
        return sequence.toString();
    }

    private static byte[] fromDna(String sequence) {
        if ((sequence.length() & 3) != 0) {
            throw new IllegalArgumentException("DNA sequence does not contain a complete UTF-8 byte sequence");
        }
        byte[] bytes = new byte[sequence.length() / 4];
        for (int index = 0; index < sequence.length(); index += 4) {
            int value = 0;
            for (int baseIndex = 0; baseIndex < 4; baseIndex++) {
                int bits = switch (sequence.charAt(index + baseIndex)) {
                    case 'A' -> 0;
                    case 'C' -> 1;
                    case 'G' -> 2;
                    case 'T' -> 3;
                    default -> throw new IllegalArgumentException(
                            "Invalid DNA base: " + sequence.charAt(index + baseIndex));
                };
                value = (value << 2) | bits;
            }
            bytes[index / 4] = (byte) value;
        }
        return bytes;
    }
}
