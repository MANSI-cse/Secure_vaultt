package com.securevault.controller;

import com.securevault.dto.AuthDtos.Credentials;
import com.securevault.dto.AuthDtos.OtpVerification;
import com.securevault.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    ResponseEntity<Map<String, Object>> register(
            @RequestBody Credentials request, HttpServletRequest httpRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                auth.register(request.email(), request.password(), httpRequest.getRemoteAddr()));
    }

    @PostMapping("/login")
    Map<String, Object> login(@RequestBody Credentials request, HttpServletRequest httpRequest) {
        return auth.login(request.email(), request.password(), httpRequest.getRemoteAddr());
    }

    @PostMapping("/verify-otp")
    Object verifyOtp(@RequestBody OtpVerification request, HttpServletRequest httpRequest) {
        return auth.verifyOtp(request.email(), request.otp(), httpRequest.getRemoteAddr());
    }
}
