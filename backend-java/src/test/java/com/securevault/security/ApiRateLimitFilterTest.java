package com.securevault.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class ApiRateLimitFilterTest {
    @Test
    void limitsAuthenticationRequestsToTwentyPerIpPerWindow() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter();
        AtomicInteger forwarded = new AtomicInteger();
        for (int attempt = 0; attempt < 20; attempt++) {
            var response = new MockHttpServletResponse();
            filter.doFilter(request("/api/auth/login"), response, (request, ignored) -> forwarded.incrementAndGet());
            assertEquals(200, response.getStatus());
        }

        var blocked = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/login"), blocked, (request, ignored) -> forwarded.incrementAndGet());
        assertEquals(429, blocked.getStatus());
        assertNotNull(blocked.getHeader("Retry-After"));
        assertEquals(20, forwarded.get());
    }

    @Test
    void limitsAllApiRequestsToTwoHundredPerIpPerWindow() throws Exception {
        ApiRateLimitFilter filter = new ApiRateLimitFilter();
        AtomicInteger forwarded = new AtomicInteger();
        for (int attempt = 0; attempt < 200; attempt++) {
            var response = new MockHttpServletResponse();
            filter.doFilter(request("/api/logs"), response, (request, ignored) -> forwarded.incrementAndGet());
            assertEquals(200, response.getStatus());
        }

        var blocked = new MockHttpServletResponse();
        filter.doFilter(request("/api/logs"), blocked, (request, ignored) -> forwarded.incrementAndGet());
        assertEquals(429, blocked.getStatus());
        assertEquals(200, forwarded.get());
    }

    private static MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setRemoteAddr("192.0.2.10");
        return request;
    }
}
