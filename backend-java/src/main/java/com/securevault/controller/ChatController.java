package com.securevault.controller;

import com.securevault.dto.ApiException;
import com.securevault.model.VaultUser;
import com.securevault.service.ChatService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    @PutMapping("/keys")
    Map<String, Object> publishKey(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal VaultUser user) {
        Object key = body.get("publicKey");
        if (!(key instanceof Map<?, ?> source)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A public P-256 key is required");
        }
        Map<String, Object> publicKey = new java.util.HashMap<>();
        source.forEach((name, value) -> {
            if (name instanceof String stringName) {
                publicKey.put(stringName, value);
            }
        });
        chat.publishPublicKey(user, publicKey);
        return Map.of("success", true);
    }

    @GetMapping("/conversations")
    Map<String, Object> conversations(@AuthenticationPrincipal VaultUser user) {
        List<Map<String, Object>> list = chat.listConversations(user);
        return Map.of("success", true, "conversations", list);
    }

    @PostMapping("/conversations")
    Map<String, Object> createConversation(
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal VaultUser user) {
        Object email = body.get("email");
        return chat.createConversation(user, email instanceof String text ? text : null);
    }

    @GetMapping("/conversations/{conversationId}/messages")
    Map<String, Object> messages(
            @PathVariable String conversationId,
            @AuthenticationPrincipal VaultUser user) {
        if (!conversationId.matches("[a-fA-F0-9]{24}")) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Conversation not found");
        }
        return Map.of("success", true, "messages", chat.getMessages(user, conversationId));
    }
}
