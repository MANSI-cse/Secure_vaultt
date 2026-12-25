package com.securevault.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class VaultUserTest {
    @Test
    void otpExpiresAtTheExactDeadline() {
        VaultUser user = new VaultUser("user", "person@example.test", "hash", null);
        Instant expiresAt = Instant.parse("2026-12-25T12:00:00Z");
        user.setOtp("otp-hash", expiresAt);

        assertTrue(user.matchesOtp("otp-hash", expiresAt.minusNanos(1)));
        assertFalse(user.matchesOtp("otp-hash", expiresAt));
    }
}
