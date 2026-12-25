package com.securevault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.securevault.dto.ApiException;
import com.securevault.model.VaultUser;
import com.securevault.repository.ChatMessageRepository;
import com.securevault.repository.ConversationRepository;
import com.securevault.repository.UserRepository;
import java.math.BigInteger;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class ChatServiceTest {
    private UserRepository users;
    private ChatService chat;
    private VaultUser first;
    private VaultUser second;

    @BeforeEach
    void setUp() {
        users = new UserRepository();
        chat = new ChatService(users, new ConversationRepository(), new ChatMessageRepository());
        var encoder = new BCryptPasswordEncoder(4);
        first = user("first@example.test", encoder);
        second = user("second@example.test", encoder);
        users.saveIfEmailAvailable(first);
        users.saveIfEmailAvailable(second);
    }

    @Test
    void requiresRecipientKeyAndOnlyMembersCanReadMessages() throws Exception {
        assertEquals(HttpStatus.CONFLICT,
                assertThrows(ApiException.class,
                        () -> chat.createConversation(first, second.getEmail())).getStatus());
        chat.publishPublicKey(second, publicJwk());
        var result = chat.createConversation(first, second.getEmail());
        @SuppressWarnings("unchecked")
        Map<String, Object> conversation = (Map<String, Object>) result.get("conversation");
        String id = (String) conversation.get("id");

        Map<String, Object> payload = Map.of(
                "version", 1,
                "iv", Base64.getEncoder().encodeToString(new byte[12]),
                "ciphertext", Base64.getEncoder().encodeToString(new byte[16]));
        chat.sendMessage(first.getId(), Map.of("conversationId", id, "encryptedPayload", payload));
        assertEquals(1, chat.getMessages(second, id).size());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ApiException.class,
                        () -> chat.getMessages(user("outsider@example.test", new BCryptPasswordEncoder(4)), id))
                        .getStatus());
    }

    @Test
    void rejectsNonCanonicalOrWrongSizedEncryptedPayloads() throws Exception {
        chat.publishPublicKey(second, publicJwk());
        @SuppressWarnings("unchecked")
        Map<String, Object> conversation = (Map<String, Object>) chat
                .createConversation(first, second.getEmail()).get("conversation");
        String id = (String) conversation.get("id");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("version", 1.5);
        payload.put("iv", Base64.getEncoder().encodeToString(new byte[12]));
        payload.put("ciphertext", Base64.getEncoder().encodeToString(new byte[16]));
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> chat.sendMessage(
                        first.getId(), Map.of("conversationId", id, "encryptedPayload", payload))).getStatus());
    }

    private VaultUser user(String email, BCryptPasswordEncoder encoder) {
        var user = new VaultUser(
                java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 24),
                email,
                encoder.encode("password"),
                "127.0.0.1");
        return user;
    }

    private static Map<String, Object> publicJwk() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        ECPublicKey publicKey = (ECPublicKey) generator.generateKeyPair().getPublic();
        return Map.of(
                "kty", "EC",
                "crv", "P-256",
                "x", Base64.getUrlEncoder().withoutPadding().encodeToString(fixed(publicKey.getW().getAffineX())),
                "y", Base64.getUrlEncoder().withoutPadding().encodeToString(fixed(publicKey.getW().getAffineY())));
    }

    private static byte[] fixed(BigInteger coordinate) {
        byte[] bytes = coordinate.toByteArray();
        byte[] output = new byte[32];
        int sourceOffset = Math.max(0, bytes.length - output.length);
        int length = Math.min(bytes.length, output.length);
        System.arraycopy(bytes, sourceOffset, output, output.length - length, length);
        return output;
    }
}
