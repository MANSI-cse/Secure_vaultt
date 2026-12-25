package com.securevault.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.securevault.model.VaultUser;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private static final TypeReference<Map<String, Object>> JSON_MAP = new TypeReference<>() {};
    private final byte[] secret;
    private final String expiration;
    private final ObjectMapper mapper = new ObjectMapper();

    public JwtService(
            @Value("${securevault.jwt-secret}") String secret,
            @Value("${securevault.jwt-expire:}") String expiration) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        if (this.secret.length == 0) {
            throw new IllegalArgumentException("JWT_SECRET is required");
        }
        this.expiration = expiration == null || expiration.isBlank() ? "1d" : expiration;
        Duration tokenLifetime = parseDuration(this.expiration);
        if (tokenLifetime.isZero() || tokenLifetime.isNegative()) {
            throw new IllegalArgumentException("JWT_EXPIRE must be greater than zero");
        }
    }

    public String createToken(VaultUser user) {
        long issuedAt = Instant.now().getEpochSecond();
        Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", user.getId());
        payload.put("iat", issuedAt);
        payload.put("exp", issuedAt + parseDuration(expiration).toMillis() / 1000.0);
        String encodedHeader = encodeJson(header);
        String encodedPayload = encodeJson(payload);
        String signingInput = encodedHeader + "." + encodedPayload;
        return signingInput + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(hmac(signingInput.getBytes(StandardCharsets.US_ASCII)));
    }

    public String readUserId(String token) {
        if (token == null) {
            throw new IllegalArgumentException("Invalid authentication token");
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("Invalid authentication token");
        }
        try {
            Map<String, Object> header = mapper.readValue(decode(parts[0]), JSON_MAP);
            Map<String, Object> payload = mapper.readValue(decode(parts[1]), JSON_MAP);
            byte[] signature = decode(parts[2]);
            byte[] expected = hmac((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
            if (!"HS256".equals(header.get("alg"))
                    || !java.security.MessageDigest.isEqual(signature, expected)) {
                throw new IllegalArgumentException("Invalid authentication token");
            }
            Object expirationClaim = payload.get("exp");
            if (!(expirationClaim instanceof Number expiresAt)
                    || expiresAt.doubleValue() <= Instant.now().toEpochMilli() / 1000.0) {
                throw new IllegalArgumentException("Invalid authentication token");
            }
            Object id = payload.get("id");
            if (!(id instanceof String userId) || userId.isBlank()) {
                throw new IllegalArgumentException("Invalid authentication token");
            }
            return userId;
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid authentication token", exception);
        }
    }

    static Duration parseDuration(String value) {
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
        if (normalized.matches("\\d+")) {
            return Duration.ofMillis(Long.parseLong(normalized));
        }
        if (!normalized.matches("\\d+(ms|s|m|h|d|w)")) {
            throw new IllegalArgumentException("JWT_EXPIRE must be a duration such as 1h or 1d");
        }
        int suffixStart = normalized.endsWith("ms") ? normalized.length() - 2 : normalized.length() - 1;
        long amount = Long.parseLong(normalized.substring(0, suffixStart));
        return switch (normalized.substring(suffixStart)) {
            case "ms" -> Duration.ofMillis(amount);
            case "s" -> Duration.ofSeconds(amount);
            case "m" -> Duration.ofMinutes(amount);
            case "h" -> Duration.ofHours(amount);
            case "d" -> Duration.ofDays(amount);
            case "w" -> Duration.ofDays(Math.multiplyExact(amount, 7));
            default -> throw new IllegalArgumentException("Unsupported JWT_EXPIRE unit");
        };
    }

    private String encodeJson(Object value) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mapper.writeValueAsBytes(value));
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Could not encode JWT", exception);
        }
    }

    private static byte[] decode(String value) {
        return Base64.getUrlDecoder().decode(value);
    }

    private byte[] hmac(byte[] input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(input);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not sign JWT", exception);
        }
    }
}
