package com.securevault.repository;

import com.securevault.model.ChatMessage;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Repository;

@Repository
public class ChatMessageRepository {
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<ChatMessage>> byConversation =
            new ConcurrentHashMap<>();

    public ChatMessage append(ChatMessage message) {
        byConversation.computeIfAbsent(message.conversationId(), ignored -> new CopyOnWriteArrayList<>())
                .add(message);
        return message;
    }

    public List<ChatMessage> latest(String conversationId, int limit) {
        List<ChatMessage> messages = byConversation.getOrDefault(
                conversationId, new CopyOnWriteArrayList<>());
        int start = Math.max(0, messages.size() - limit);
        return List.copyOf(messages.subList(start, messages.size()));
    }
}
