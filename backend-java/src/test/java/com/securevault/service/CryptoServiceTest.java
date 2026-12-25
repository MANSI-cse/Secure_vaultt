package com.securevault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CryptoServiceTest {
    private final CryptoService crypto = new CryptoService("0123456789abcdef0123456789abcdef");

    @Test
    void gcmPayloadRoundTripsUtf8AndUsesLegacyFieldOrder() {
        String text = "SecureVault — café";
        String payload = crypto.encrypt(text);
        assertEquals(3, payload.split(":", -1).length);
        assertEquals(24, payload.split(":", -1)[0].length());
        assertEquals(32, payload.split(":", -1)[1].length());
        assertEquals(text, crypto.decrypt(payload));
        assertNotEquals(payload, crypto.encrypt(text));
    }

    @Test
    void rejectsMalformedAndTamperedPayloads() {
        assertThrows(IllegalArgumentException.class, () -> crypto.decrypt("not-an-iv:ciphertext"));
        String[] parts = crypto.encrypt("tamper check").split(":");
        parts[1] = (parts[1].charAt(0) == '0' ? "1" : "0") + parts[1].substring(1);
        assertThrows(IllegalArgumentException.class, () -> crypto.decrypt(String.join(":", parts)));
        assertEquals("", crypto.decrypt(crypto.encrypt("")));
    }
}
