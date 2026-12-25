package com.securevault.model;

import java.time.Instant;

public record AuditLog(
        String id,
        String userId,
        String action,
        String details,
        String ipAddress,
        String previousHash,
        String currentHash,
        Instant timestamp) {}
