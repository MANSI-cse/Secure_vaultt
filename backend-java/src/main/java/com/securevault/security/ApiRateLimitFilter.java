package com.securevault.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class ApiRateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MILLIS = Duration.ofMinutes(15).toMillis();
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/")
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String ipAddress = request.getRemoteAddr();
        if (!consume("api:" + ipAddress, 200, response)) {
            return;
        }
        if (request.getRequestURI().startsWith("/api/auth/")
                && !consume("auth:" + ipAddress, 20, response)) {
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean consume(String key, int limit, HttpServletResponse response) throws IOException {
        long now = System.currentTimeMillis();
        Window window = windows.compute(key, (ignored, current) -> {
            if (current == null || now - current.startedAt >= WINDOW_MILLIS) {
                return new Window(now, 1);
            }
            synchronized (current) {
                current.count++;
            }
            return current;
        });
        int remaining;
        long resetSeconds;
        synchronized (window) {
            remaining = Math.max(0, limit - window.count);
            resetSeconds = Math.max(1, (window.startedAt + WINDOW_MILLIS - now + 999) / 1000);
            if (window.count <= limit) {
                response.setHeader("RateLimit", "\"" + limit + "-in-900s\"; r=" + remaining
                        + "; t=" + resetSeconds);
                return true;
            }
        }
        response.setStatus(429);
        response.setContentType("text/plain;charset=UTF-8");
        response.setHeader("Retry-After", Long.toString(resetSeconds));
        response.getWriter().write("Too many requests, please try again later.");
        return false;
    }

    private static final class Window {
        private final long startedAt;
        private int count;

        private Window(long startedAt, int count) {
            this.startedAt = startedAt;
            this.count = count;
        }
    }
}
