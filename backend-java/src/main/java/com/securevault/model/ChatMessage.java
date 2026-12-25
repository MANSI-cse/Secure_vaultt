package com.securevault.model;

import java.time.Instant;
import java.util.Map;

public record ChatMessage(
        String id,
        String conversationId,
        String senderId,
        Map<String, Object> encryptedPayload,
        Instant createdAt) {}
