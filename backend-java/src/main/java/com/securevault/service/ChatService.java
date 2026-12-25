package com.securevault.service;

import com.securevault.dto.ApiException;
import com.securevault.model.ChatMessage;
import com.securevault.model.Conversation;
import com.securevault.model.VaultUser;
import com.securevault.repository.ChatMessageRepository;
import com.securevault.repository.ConversationRepository;
import com.securevault.repository.UserRepository;
import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.InvalidKeySpecException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ChatService {
    private static final BigInteger ZERO = BigInteger.ZERO;
    private final UserRepository users;
    private final ConversationRepository conversations;
    private final ChatMessageRepository messages;

    public ChatService(
            UserRepository users,
            ConversationRepository conversations,
            ChatMessageRepository messages) {
        this.users = users;
        this.conversations = conversations;
        this.messages = messages;
    }

    public void publishPublicKey(VaultUser user, Map<String, Object> publicKey) {
        if (!validPublicKey(publicKey)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A public P-256 key is required");
        }
        user.setPublicKey(publicKey);
    }

    public List<Map<String, Object>> listConversations(VaultUser user) {
        return conversations.findByParticipant(user.getId()).stream()
                .map(conversation -> {
                    String otherId = conversation.participants().stream()
                            .filter(id -> !id.equals(user.getId())).findFirst().orElseThrow();
                    VaultUser other = users.findById(otherId).orElseThrow();
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", conversation.id());
                    item.put("participant", participantView(other, true));
                    item.put("updatedAt", conversation.updatedAt());
                    return item;
                }).toList();
    }

    public Map<String, Object> createConversation(VaultUser currentUser, String inputEmail) {
        String email = inputEmail == null ? "" : inputEmail.trim().toLowerCase(java.util.Locale.ROOT);
        VaultUser recipient = users.findByEmail(email).orElse(null);
        if (recipient == null || recipient.getId().equals(currentUser.getId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "A different registered recipient is required");
        }
        if (recipient.getPublicKey() == null) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "The recipient has not set up an encryption key yet");
        }

        List<String> participantIds = new ArrayList<>(List.of(currentUser.getId(), recipient.getId()));
        participantIds.sort(Comparator.naturalOrder());
        String participantKey = String.join(":", participantIds);
        Conversation conversation = conversations.findOrCreate(participantIds, participantKey);
        return Map.of(
                "success", true,
                "conversation", Map.of(
                        "id", conversation.id(),
                        "participant", participantView(recipient, true)));
    }

    public List<Map<String, Object>> getMessages(VaultUser user, String conversationId) {
        Conversation conversation = conversations.findById(conversationId).orElse(null);
        if (conversation == null || !conversation.participants().contains(user.getId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Conversation not found");
        }
        return messages.latest(conversationId, 100).stream().map(ChatService::messageView).toList();
    }

    public boolean isParticipant(String conversationId, String userId) {
        return conversations.findById(conversationId)
                .map(conversation -> conversation.participants().contains(userId))
                .orElse(false);
    }

    public ChatMessage sendMessage(String userId, Map<String, Object> data) {
        String conversationId = data == null ? null : stringValue(data.get("conversationId"));
        Conversation conversation = conversationId == null ? null
                : conversations.findById(conversationId).orElse(null);
        if (conversation == null || !conversation.participants().contains(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not a participant in this conversation");
        }
        Object rawPayload = data.get("encryptedPayload");
        if (!(rawPayload instanceof Map<?, ?> source)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A valid encrypted message is required");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        source.forEach((key, value) -> {
            if (key instanceof String name) {
                payload.put(name, value);
            }
        });
        if (!validEncryptedPayload(payload)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A valid encrypted message is required");
        }
        ChatMessage message = new ChatMessage(
                UUID.randomUUID().toString().replace("-", "").substring(0, 24),
                conversation.id(),
                userId,
                Map.of("version", 1, "iv", payload.get("iv"), "ciphertext", payload.get("ciphertext")),
                java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
        messages.append(message);
        conversations.updateTimestamp(conversation.id(), message.createdAt());
        return message;
    }

    public static Map<String, Object> messageView(ChatMessage message) {
        return Map.of(
                "_id", message.id(),
                "conversationId", message.conversationId(),
                "senderId", message.senderId(),
                "encryptedPayload", message.encryptedPayload(),
                "createdAt", message.createdAt());
    }

    private static Map<String, Object> participantView(VaultUser user, boolean includeMongoId) {
        Map<String, Object> view = new LinkedHashMap<>();
        if (includeMongoId) {
            view.put("_id", user.getId());
        }
        view.put("id", user.getId());
        view.put("email", user.getEmail());
        view.put("publicKey", user.getPublicKey());
        return view;
    }

    private static boolean validEncryptedPayload(Map<String, Object> payload) {
        if (!(payload.get("version") instanceof Number version) || version.doubleValue() != 1.0
                || !(payload.get("iv") instanceof String iv)
                || !(payload.get("ciphertext") instanceof String ciphertext)) {
            return false;
        }
        try {
            byte[] ivBytes = Base64.getDecoder().decode(iv);
            byte[] cipherBytes = Base64.getDecoder().decode(ciphertext);
            return ivBytes.length == 12
                    && cipherBytes.length >= 16
                    && cipherBytes.length <= 32 * 1024
                    && Base64.getEncoder().encodeToString(ivBytes).equals(iv)
                    && Base64.getEncoder().encodeToString(cipherBytes).equals(ciphertext);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static boolean validPublicKey(Map<String, Object> publicKey) {
        if (publicKey == null
                || !"EC".equals(publicKey.get("kty"))
                || !"P-256".equals(publicKey.get("crv"))
                || publicKey.containsKey("d")
                || !(publicKey.get("x") instanceof String xValue)
                || !(publicKey.get("y") instanceof String yValue)) {
            return false;
        }
        try {
            byte[] xBytes = Base64.getUrlDecoder().decode(xValue);
            byte[] yBytes = Base64.getUrlDecoder().decode(yValue);
            if (xBytes.length != 32 || yBytes.length != 32) {
                return false;
            }
            BigInteger x = new BigInteger(1, xBytes);
            BigInteger y = new BigInteger(1, yBytes);
            AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec("secp256r1"));
            ECParameterSpec curve = parameters.getParameterSpec(ECParameterSpec.class);
            BigInteger prime = ((java.security.spec.ECFieldFp) curve.getCurve().getField()).getP();
            if (x.compareTo(prime) >= 0 || y.compareTo(prime) >= 0) {
                return false;
            }
            BigInteger left = y.multiply(y).mod(prime);
            BigInteger right = x.multiply(x).multiply(x)
                    .add(curve.getCurve().getA().multiply(x))
                    .add(curve.getCurve().getB())
                    .mod(prime);
            return left.equals(right) && !x.equals(ZERO);
        } catch (Exception exception) {
            return false;
        }
    }

    private static String stringValue(Object value) {
        return value instanceof String text ? text : null;
    }
}
