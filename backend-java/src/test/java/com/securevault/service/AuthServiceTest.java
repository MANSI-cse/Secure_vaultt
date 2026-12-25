package com.securevault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.securevault.dto.ApiException;
import com.securevault.repository.AuditLogRepository;
import com.securevault.repository.UserRepository;
import com.securevault.security.JwtService;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class AuthServiceTest {
    private UserRepository users;
    private OtpMailService mail;
    private AuthService auth;
    private AtomicReference<String> otp;

    @BeforeEach
    void setUp() {
        users = new UserRepository();
        mail = mock(OtpMailService.class);
        otp = new AtomicReference<>();
        doAnswer(invocation -> {
            otp.set(invocation.getArgument(1));
            return true;
        }).when(mail).send(anyString(), anyString());
        auth = new AuthService(
                users,
                new BCryptPasswordEncoder(10),
                mail,
                new JwtService("a-32-byte-long-jwt-secret-for-tests", "1h"),
                new AuditLogService(new AuditLogRepository()));
    }

    @Test
    void registrationOtpVerificationIssuesJwtAndConsumesOtp() {
        auth.register(" Person@Example.test ", "correct-password", "127.0.0.1");
        auth.login("person@example.test", "correct-password", "127.0.0.1");

        var result = auth.verifyOtp("person@example.test", otp.get(), "127.0.0.1");
        assertNotNull(result.token());
        assertEquals("person@example.test", result.user().email());
        assertEquals("Low", result.user().riskScore());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class,
                        () -> auth.verifyOtp("person@example.test", otp.get(), "127.0.0.1")).getStatus());
    }

    @Test
    void failedPasswordAndFiveOtpAttemptsAreLocked() {
        auth.register("person@example.test", "correct-password", "127.0.0.1");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class,
                        () -> auth.login("person@example.test", "wrong-password", "127.0.0.1")).getStatus());
        auth.login("person@example.test", "correct-password", "127.0.0.1");
        String wrongOtp = "000000".equals(otp.get()) ? "000001" : "000000";
        for (int attempt = 0; attempt < 5; attempt++) {
            assertEquals(HttpStatus.BAD_REQUEST,
                    assertThrows(ApiException.class,
                            () -> auth.verifyOtp("person@example.test", wrongOtp, "127.0.0.1")).getStatus());
        }
        assertEquals(HttpStatus.FORBIDDEN,
                assertThrows(ApiException.class,
                        () -> auth.verifyOtp("person@example.test", otp.get(), "127.0.0.1")).getStatus());
    }
}
