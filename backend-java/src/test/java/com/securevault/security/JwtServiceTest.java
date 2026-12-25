package com.securevault.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.securevault.model.VaultUser;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class JwtServiceTest {
    @Test
    void readsExistingHs256TokensAndSignsWithShortLegacySecrets() throws Exception {
        String secret = "short-secret";
        JwtService service = new JwtService(secret, "");
        String encodedHeader = encode(Map.of("alg", "HS256", "typ", "JWT"));
        String encodedPayload = encode(Map.of(
                "id", "0123456789abcdef01234567",
                "iat", Instant.now().getEpochSecond(),
                "exp", Instant.now().plusSeconds(60).getEpochSecond()));
        String unsigned = encodedHeader + "." + encodedPayload;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String nodeStyleToken = unsigned + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(
                        mac.doFinal(unsigned.getBytes(StandardCharsets.US_ASCII)));
        assertEquals("0123456789abcdef01234567", service.readUserId(nodeStyleToken));

        String generated = service.createToken(new VaultUser(
                "abcdef0123456789abcdef01", "person@example.test", "hash", null));
        assertEquals("abcdef0123456789abcdef01", service.readUserId(generated));
    }

    @Test
    void rejectsTamperedOrExpiredTokens() throws Exception {
        JwtService service = new JwtService("secret", "");
        String header = encode(Map.of("alg", "HS256"));
        String payload = encode(Map.of("id", "user", "exp", 1));
        String unsigned = header + "." + payload;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String token = unsigned + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(
                        mac.doFinal(unsigned.getBytes(StandardCharsets.US_ASCII)));
        assertThrows(IllegalArgumentException.class, () -> service.readUserId(token));
        assertThrows(IllegalArgumentException.class, () -> service.readUserId(token + "x"));
    }

    @Test
    void generatedTokensHaveExpiryByDefaultAndMissingExpiryIsRejected() throws Exception {
        JwtService service = new JwtService("secret", "");
        String token = service.createToken(new VaultUser(
                "abcdef0123456789abcdef01", "person@example.test", "hash", null));
        String[] parts = token.split("\\.");
        Map<String, Object> payload = new ObjectMapper().readValue(
                Base64.getUrlDecoder().decode(parts[1]),
                new com.fasterxml.jackson.core.type.TypeReference<>() {});
        assertTrue(((Number) payload.get("exp")).longValue() > ((Number) payload.get("iat")).longValue());
        assertEquals("abcdef0123456789abcdef01", service.readUserId(token));

        String header = encode(Map.of("alg", "HS256", "typ", "JWT"));
        String missingExpiry = encode(Map.of("id", "user", "iat", Instant.now().getEpochSecond()));
        String unsigned = header + "." + missingExpiry;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String tokenWithoutExpiry = unsigned + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(
                        mac.doFinal(unsigned.getBytes(StandardCharsets.US_ASCII)));
        assertThrows(IllegalArgumentException.class, () -> service.readUserId(tokenWithoutExpiry));
    }

    private static String encode(Object value) throws Exception {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(new ObjectMapper().writeValueAsBytes(value));
    }
}
