package com.securevault.service;

import com.securevault.dto.ApiException;
import com.securevault.dto.AuthDtos.AuthResponse;
import com.securevault.dto.AuthDtos.PublicUser;
import com.securevault.model.VaultUser;
import com.securevault.repository.UserRepository;
import com.securevault.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final OtpMailService mail;
    private final JwtService jwt;
    private final AuditLogService auditLogs;

    public AuthService(
            UserRepository users,
            PasswordEncoder passwords,
            OtpMailService mail,
            JwtService jwt,
            AuditLogService auditLogs) {
        this.users = users;
        this.passwords = passwords;
        this.mail = mail;
        this.jwt = jwt;
        this.auditLogs = auditLogs;
    }

    public java.util.Map<String, Object> register(String inputEmail, String password, String ipAddress) {
        String email = normalizeEmail(inputEmail);
        if (email == null || !EMAIL.matcher(email).matches() || password == null || password.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "A valid email and password of at least 8 characters are required");
        }
        VaultUser user = new VaultUser(
                UUID.randomUUID().toString().replace("-", "").substring(0, 24),
                email,
                passwords.encode(password),
                ipAddress);
        if (!users.saveIfEmailAvailable(user)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "User already exists");
        }
        auditLogs.add(user, "REGISTER", "User registered: " + email, ipAddress);
        return java.util.Map.of("success", true, "msg", "Registration successful! Please login.");
    }

    public java.util.Map<String, Object> login(String inputEmail, String password, String ipAddress) {
        String email = normalizeEmail(inputEmail);
        VaultUser user = email == null ? null : users.findByEmail(email).orElse(null);
        if (user == null) {
            auditLogs.add(null, "LOGIN_FAILURE", "Attempt with non-existent email", ipAddress);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid credentials");
        }
        Instant now = Instant.now();
        synchronized (user) {
            if (user.getAccountLockedUntil() != null && user.getAccountLockedUntil().isAfter(now)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Account locked due to multiple failed attempts");
            }
            if (password == null || !passwords.matches(password, user.getPasswordHash())) {
                user.recordFailedLogin(now);
                auditLogs.add(user, "LOGIN_FAILURE",
                        "Failed attempt: " + user.getFailedLoginAttempts(), ipAddress);
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid credentials");
            }

            String otp = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(900_000) + 100_000);
            user.setOtp(sha256(otp), now.plusSeconds(10 * 60));
            mail.send(user.getEmail(), otp);
            auditLogs.add(user, "LOGIN_STAGE1", "OTP sent", ipAddress);
        }
        return java.util.Map.of("success", true, "msg", "OTP sent. Please check your email.");
    }

    public AuthResponse verifyOtp(String inputEmail, String otp, String ipAddress) {
        String email = normalizeEmail(inputEmail);
        VaultUser user = email == null ? null : users.findByEmail(email).orElse(null);
        if (user == null) {
            auditLogs.add(null, "OTP_FAILURE", "Invalid/Expired OTP", ipAddress);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or Expired OTP");
        }
        Instant now = Instant.now();
        synchronized (user) {
            if (user.isOtpLocked(now)) {
                throw new ApiException(HttpStatus.FORBIDDEN,
                        "Too many OTP attempts. Please try again later.");
            }
            String otpHash = sha256(String.valueOf(otp));
            if (!user.matchesOtp(otpHash, now)) {
                user.recordFailedOtp(now);
                auditLogs.add(user, "OTP_FAILURE", "Invalid/Expired OTP", ipAddress);
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or Expired OTP");
            }

            user.completeLogin(ipAddress);
            String token = jwt.createToken(user);
            auditLogs.add(user, "LOGIN_SUCCESS", "Successful login", ipAddress);
            return new AuthResponse(true, token, new PublicUser(user.getId(), user.getEmail(), user.getRiskScore()));
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
