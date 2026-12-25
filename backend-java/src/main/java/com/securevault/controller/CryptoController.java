package com.securevault.controller;

import com.securevault.dto.ApiException;
import com.securevault.dto.CryptoDtos.DecryptRequest;
import com.securevault.dto.CryptoDtos.DecryptResponse;
import com.securevault.dto.CryptoDtos.EncryptRequest;
import com.securevault.dto.CryptoDtos.EncryptResponse;
import com.securevault.model.VaultUser;
import com.securevault.service.AuditLogService;
import com.securevault.service.CryptoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/crypto")
public class CryptoController {
    private final CryptoService crypto;
    private final AuditLogService auditLogs;

    public CryptoController(CryptoService crypto, AuditLogService auditLogs) {
        this.crypto = crypto;
        this.auditLogs = auditLogs;
    }

    @PostMapping("/encrypt")
    EncryptResponse encrypt(
            @RequestBody EncryptRequest request,
            @AuthenticationPrincipal VaultUser user,
            HttpServletRequest httpRequest) {
        try {
            String encrypted = crypto.encrypt(request.text());
            String qrCode = crypto.qrDataUrl(encrypted);
            auditLogs.add(user, "ENCRYPTION", "Text encrypted manually", httpRequest.getRemoteAddr());
            return new EncryptResponse(true, encrypted, qrCode);
        } catch (RuntimeException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Encryption failed: " + exception.getMessage());
        }
    }

    @PostMapping("/decrypt")
    DecryptResponse decrypt(
            @RequestBody DecryptRequest request,
            @AuthenticationPrincipal VaultUser user,
            HttpServletRequest httpRequest) {
        try {
            String decrypted = crypto.decrypt(request.encryptedData());
            auditLogs.add(user, "DECRYPTION", "Text decrypted manually", httpRequest.getRemoteAddr());
            return new DecryptResponse(true, decrypted);
        } catch (RuntimeException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Decryption failed. Hint: Session may have expired or data is malformed.");
        }
    }
}
