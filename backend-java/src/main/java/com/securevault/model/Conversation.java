package com.securevault.model;

import java.time.Instant;
import java.util.List;

public record Conversation(
        String id,
        List<String> participants,
        String participantKey,
        Instant createdAt,
        Instant updatedAt) {
    public Conversation withUpdatedAt(Instant timestamp) {
        return new Conversation(id, participants, participantKey, createdAt, timestamp);
    }
}
