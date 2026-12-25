package com.securevault.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChatSocketHandlerTest {
    @Test
    void allowsSixtyMessagesAndLimitsTheNextMessagePerSocket() {
        ChatSocketHandler handler = new ChatSocketHandler(null, null);
        UUID sessionId = UUID.randomUUID();

        for (int message = 0; message < 60; message++) {
            assertFalse(handler.rateLimited(sessionId));
        }
        assertTrue(handler.rateLimited(sessionId));
    }
}
