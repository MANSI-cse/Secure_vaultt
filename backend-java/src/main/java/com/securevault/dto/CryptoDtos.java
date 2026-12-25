package com.securevault.dto;

public final class CryptoDtos {
    private CryptoDtos() {}

    public record EncryptRequest(String text) {}
    public record DecryptRequest(String encryptedData) {}
    public record EncryptResponse(boolean success, String encryptedData, String qrCode) {}
    public record DecryptResponse(boolean success, String decryptedData) {}
}
