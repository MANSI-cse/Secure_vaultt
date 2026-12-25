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
        String currentHash;
        try {
            currentHash = HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
        return logs.append(new AuditLog(
                UUID.randomUUID().toString().replace("-", "").substring(0, 24),
                userId, action, details, ipAddress, previousHash, currentHash, timestamp));
    }
}
