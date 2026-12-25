package com.securevault.service;

import com.securevault.model.AuditLog;
import com.securevault.model.VaultUser;
import com.securevault.repository.AuditLogRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AuditLogService {
    private static final String INITIAL_HASH = "0".repeat(64);
    private static final DateTimeFormatter JS_ISO_TIMESTAMP =
            new DateTimeFormatterBuilder().appendInstant(3).toFormatter();
    private final AuditLogRepository logs;

    public AuditLogService(AuditLogRepository logs) {
        this.logs = logs;
    }

    public synchronized AuditLog add(VaultUser user, String action, String details, String ipAddress) {
        String previousHash = logs.latestHashOr(INITIAL_HASH);
        Instant timestamp = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        String userId = user == null ? null : user.getId();
        String input = (userId == null ? "system" : userId)
                + "-" + action
                + "-" + details
                + "-" + (ipAddress == null ? "undefined" : ipAddress)
                + "-" + previousHash
                + "-" + JS_ISO_TIMESTAMP.format(timestamp);
        String currentHash = sha256(input);
        return logs.append(new AuditLog(
                UUID.randomUUID().toString().replace("-", "").substring(0, 24),
                userId, action, details, ipAddress, previousHash, currentHash, timestamp));
    }

    public boolean verifyChain() {
        String expectedPreviousHash = INITIAL_HASH;
        for (AuditLog log : logs.allInAppendOrder()) {
            if (log == null
                    || log.timestamp() == null
                    || log.previousHash() == null
                    || log.currentHash() == null
                    || !expectedPreviousHash.equals(log.previousHash())
                    || !MessageDigest.isEqual(
                            sha256(hashInput(log)).getBytes(StandardCharsets.US_ASCII),
                            log.currentHash().getBytes(StandardCharsets.US_ASCII))) {
                return false;
            }
            expectedPreviousHash = log.currentHash();
        }
        return true;
    }

    private static String hashInput(AuditLog log) {
        return (log.userId() == null ? "system" : log.userId())
                + "-" + log.action()
                + "-" + log.details()
                + "-" + (log.ipAddress() == null ? "undefined" : log.ipAddress())
                + "-" + log.previousHash()
                + "-" + JS_ISO_TIMESTAMP.format(log.timestamp());
    }

    private static String sha256(String input) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
