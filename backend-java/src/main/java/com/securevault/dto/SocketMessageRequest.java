package com.securevault.dto;

import java.util.LinkedHashMap;
import java.util.Map;

public record SocketMessageRequest(String conversationId, Map<String, Object> encryptedPayload) {
    public Map<String, Object> asMap() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("conversationId", conversationId);
        value.put("encryptedPayload", encryptedPayload);
        return value;
    }
}
