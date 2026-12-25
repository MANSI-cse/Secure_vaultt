package com.securevault.model;

import java.time.Instant;
import java.util.Map;

public final class VaultUser {
    private final String id;
    private final String email;
    private final String passwordHash;
    private int failedLoginAttempts;
    private Instant accountLockedUntil;
    private String otpSecret;
    private Instant otpExpiry;
    private int otpFailedAttempts;
    private Instant otpLockedUntil;
    private String lastLoginIp;
    private String riskScore = "Low";
    private Map<String, Object> publicKey;

    public VaultUser(String id, String email, String passwordHash, String lastLoginIp) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.lastLoginIp = lastLoginIp;
    }

    public String getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public synchronized int getFailedLoginAttempts() { return failedLoginAttempts; }
    public synchronized Instant getAccountLockedUntil() { return accountLockedUntil; }
    public synchronized String getOtpSecret() { return otpSecret; }
    public synchronized Instant getOtpExpiry() { return otpExpiry; }
    public synchronized int getOtpFailedAttempts() { return otpFailedAttempts; }
    public synchronized Instant getOtpLockedUntil() { return otpLockedUntil; }
    public synchronized String getLastLoginIp() { return lastLoginIp; }
    public synchronized String getRiskScore() { return riskScore; }
    public synchronized Map<String, Object> getPublicKey() { return publicKey; }

    public synchronized void recordFailedLogin(Instant now) {
        failedLoginAttempts++;
        if (failedLoginAttempts >= 3) {
            accountLockedUntil = now.plusSeconds(15 * 60);
            riskScore = "High";
        }
    }

    public synchronized void setOtp(String hashedOtp, Instant expiresAt) {
        otpSecret = hashedOtp;
        otpExpiry = expiresAt;
        otpFailedAttempts = 0;
        otpLockedUntil = null;
    }

    public synchronized boolean isOtpLocked(Instant now) {
        return otpLockedUntil != null && otpLockedUntil.isAfter(now);
    }

    public synchronized void recordFailedOtp(Instant now) {
        otpFailedAttempts++;
        if (otpFailedAttempts >= 5) {
            otpLockedUntil = now.plusSeconds(15 * 60);
        }
    }

    public synchronized boolean matchesOtp(String hash, Instant now) {
        return otpSecret != null
                && otpExpiry != null
                && !otpExpiry.isBefore(now)
                && java.security.MessageDigest.isEqual(
                        otpSecret.getBytes(java.nio.charset.StandardCharsets.US_ASCII),
                        hash.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }

    public synchronized void completeLogin(String ipAddress) {
        otpSecret = null;
        otpExpiry = null;
        otpFailedAttempts = 0;
        otpLockedUntil = null;
        failedLoginAttempts = 0;
        lastLoginIp = ipAddress;
    }

    public synchronized void setPublicKey(Map<String, Object> publicKey) {
        this.publicKey = Map.copyOf(publicKey);
    }
}
