package com.securevault.service;

import com.corundumstudio.socketio.AuthTokenResult;
import com.corundumstudio.socketio.AckRequest;
import com.corundumstudio.socketio.SocketIOClient;
import com.corundumstudio.socketio.SocketIOServer;
import com.securevault.dto.ApiException;
import com.securevault.dto.SocketMessageRequest;
import com.securevault.model.ChatMessage;
import com.securevault.security.JwtService;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ChatSocketHandler {
    private static final Logger logger = LoggerFactory.getLogger(ChatSocketHandler.class);
    private static final long WINDOW_MILLIS = 60_000;
    private final JwtService jwt;
    private final ChatService chat;
    private final ConcurrentHashMap<UUID, MessageWindow> messageWindows = new ConcurrentHashMap<>();

    public ChatSocketHandler(JwtService jwt, ChatService chat) {
        this.jwt = jwt;
        this.chat = chat;
    }

    public void register(SocketIOServer server) {
        var namespace = server.addNamespace("/");
        namespace.addAuthTokenListener((authToken, client) -> authenticate(authToken, client));
        server.addEventListener("join_room", String.class, this::joinRoom);
        server.addEventListener("send_message", SocketMessageRequest.class, this::sendMessage);
        server.addDisconnectListener(client -> messageWindows.remove(client.getSessionId()));
    }

    private AuthTokenResult authenticate(Object authToken, SocketIOClient client) {
        if (!(authToken instanceof Map<?, ?> auth) || !(auth.get("token") instanceof String token)
                || token.isBlank()) {
            return new AuthTokenResult(false, Map.of("message", "Authentication required"));
        }
        try {
            String userId = jwt.readUserId(token);
            client.set("userId", userId);
            return AuthTokenResult.AuthTokenResultSuccess;
        } catch (RuntimeException exception) {
            return new AuthTokenResult(false, Map.of("message", "Invalid authentication token"));
        }
    }

    private void joinRoom(SocketIOClient client, String conversationId, AckRequest ignored) {
        String userId = client.get("userId");
        if (!chat.isParticipant(conversationId, userId)) {
            client.sendEvent("room_error", Map.of("msg", "You are not a participant in this conversation"));
            return;
        }
        client.joinRoom("conversation:" + conversationId);
    }

    private void sendMessage(SocketIOClient client, SocketMessageRequest request, AckRequest ack) {
        Map<String, Object> result;
        if (rateLimited(client.getSessionId())) {
            result = Map.of("success", false, "msg", "Message rate limit exceeded. Try again in a minute.");
            acknowledge(ack, result);
            return;
        }
        try {
            ChatMessage message = chat.sendMessage(
                    client.get("userId"), request == null ? null : request.asMap());
            serverBroadcast(client, message);
            result = Map.of("success", true);
        } catch (ApiException exception) {
            result = Map.of("success", false, "msg", exception.getMessage());
            client.sendEvent("room_error", Map.of("msg", exception.getMessage()));
        } catch (RuntimeException exception) {
            logger.error("Unable to send chat message", exception);
            result = Map.of("success", false, "msg", "Unable to send this message");
            client.sendEvent("room_error", Map.of("msg", "Unable to send this message"));
        }
        acknowledge(ack, result);
    }

    private void serverBroadcast(SocketIOClient client, ChatMessage message) {
        client.getNamespace().getRoomOperations("conversation:" + message.conversationId())
                .sendEvent("receive_message", ChatService.messageView(message));
    }

    private boolean rateLimited(UUID sessionId) {
        long now = System.currentTimeMillis();
        MessageWindow window = messageWindows.compute(sessionId, (ignored, current) -> {
            if (current == null || now - current.windowStart >= WINDOW_MILLIS) {
                return new MessageWindow(now, 0);
            }
            return current;
        });
        synchronized (window) {
            if (window.count >= 60) {
                return true;
            }
            window.count++;
            return false;
        }
    }

    private static void acknowledge(AckRequest ack, Map<String, Object> response) {
        if (ack.isAckRequested()) {
            ack.sendAckData(response);
        }
    }

    private static final class MessageWindow {
        private final long windowStart;
        private int count;

        private MessageWindow(long windowStart, int count) {
            this.windowStart = windowStart;
            this.count = count;
        }
    }
}
