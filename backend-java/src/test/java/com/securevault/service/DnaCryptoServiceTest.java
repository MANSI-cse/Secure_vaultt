package com.securevault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DnaCryptoServiceTest {
    private final DnaCryptoService dna = new DnaCryptoService();

    @Test
    void encryptedUtf8RoundTripsAsAcgtAndRequiresPassword() {
        String sequence = dna.encode("secret café", "correct-password");
        assertTrue(sequence.matches("[ACGT]+"));
        assertEquals("secret café", dna.decode(sequence, "correct-password"));
        assertThrows(IllegalArgumentException.class, () -> dna.decode(sequence, "wrong-password"));
        String altered = (sequence.charAt(0) == 'A' ? "C" : "A") + sequence.substring(1);
        assertThrows(IllegalArgumentException.class, () -> dna.decode(altered, "correct-password"));
        assertThrows(IllegalArgumentException.class, () -> dna.encode("secret", "short"));
    }
}
