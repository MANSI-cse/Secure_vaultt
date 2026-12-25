package com.securevault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.securevault.repository.AuditLogRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class AuditLogServiceTest {
    @Test
    void hashUsesLegacyFieldOrderAndChainsToPreviousRecord() throws Exception {
        AuditLogRepository repository = new AuditLogRepository();
        AuditLogService logs = new AuditLogService(repository);
        var first = logs.add(null, "LOGIN_FAILURE", "No user", "127.0.0.1");
        String expectedInput = "system-LOGIN_FAILURE-No user-127.0.0.1-"
                + "0".repeat(64) + "-" + new java.time.format.DateTimeFormatterBuilder()
                        .appendInstant(3).toFormatter().format(first.timestamp());
        String expectedHash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(expectedInput.getBytes(StandardCharsets.UTF_8)));
        assertEquals(expectedHash, first.currentHash());

        var second = logs.add(null, "LOGIN_FAILURE", "No user", "127.0.0.1");
        assertEquals(first.currentHash(), second.previousHash());
    }
}
