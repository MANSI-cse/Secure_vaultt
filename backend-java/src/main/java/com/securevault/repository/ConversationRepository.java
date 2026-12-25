package com.securevault.repository;

import com.securevault.model.Conversation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
public class ConversationRepository {
    private final ConcurrentHashMap<String, Conversation> byId = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> idByParticipantKey = new ConcurrentHashMap<>();

    public Optional<Conversation> findById(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public synchronized Conversation findOrCreate(List<String> participants, String participantKey) {
        String existingId = idByParticipantKey.get(participantKey);
        if (existingId != null) {
            return byId.get(existingId);
        }
        var now = java.time.Instant.now();
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        Conversation conversation = new Conversation(id, List.copyOf(participants), participantKey, now, now);
        byId.put(id, conversation);
        idByParticipantKey.put(participantKey, id);
        return conversation;
    }

    public void updateTimestamp(String id, java.time.Instant timestamp) {
        byId.computeIfPresent(id, (key, value) -> value.withUpdatedAt(timestamp));
    }

    public List<Conversation> findByParticipant(String userId) {
        ArrayList<Conversation> result = new ArrayList<>();
        for (Conversation conversation : byId.values()) {
            if (conversation.participants().contains(userId)) {
                result.add(conversation);
            }
        }
        result.sort(Comparator.comparing(Conversation::updatedAt).reversed());
        return result;
    }
}
