package com.securevault.dto;

public final class AuthDtos {
    private AuthDtos() {}

    public record Credentials(String email, String password) {}
    public record OtpVerification(String email, String otp) {}
    public record PublicUser(String id, String email, String riskScore) {}
    public record AuthResponse(boolean success, String token, PublicUser user) {}
}
