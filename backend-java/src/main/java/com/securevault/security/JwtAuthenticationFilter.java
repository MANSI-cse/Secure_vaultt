package com.securevault.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.securevault.model.VaultUser;
import com.securevault.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository users;
    private final ObjectMapper mapper;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository users, ObjectMapper mapper) {
        this.jwtService = jwtService;
        this.users = users;
        this.mapper = mapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/api/auth/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            String userId = jwtService.readUserId(authorization.substring(7));
            VaultUser user = users.findById(userId).orElse(null);
            if (user == null) {
                if (isFlaskApi(request)) {
                    writeFlaskUnauthorized(response, "Invalid authentication token");
                } else {
                    writeUnauthorized(response, "Session expired. Please login again.");
                }
                return;
            }
            var authentication = new UsernamePasswordAuthenticationToken(user, null, java.util.List.of());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (RuntimeException exception) {
            if (isFlaskApi(request)) {
                writeFlaskUnauthorized(response, "Invalid authentication token");
            } else {
                writeUnauthorized(response, "Not authorized");
            }
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), Map.of("success", false, "msg", message));
    }

    private void writeFlaskUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), Map.of("error", message));
    }

    private static boolean isFlaskApi(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/api/stego/")
                || request.getRequestURI().startsWith("/api/ai/");
    }
}
