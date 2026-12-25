package com.securevault.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class OtpMailService {
    private final JavaMailSender mailSender;
    private final String emailUser;
    private final boolean mockEmail;

    public OtpMailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String emailUser,
            @Value("${securevault.mock-email:false}") boolean mockEmail) {
        this.mailSender = mailSender;
        this.emailUser = emailUser;
        this.mockEmail = mockEmail;
    }

    public boolean send(String email, String otp) {
        if (mockEmail) {
            return true;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(emailUser);
            helper.setTo(email);
            helper.setSubject("SecureVault - Authentication OTP");
            helper.setText("<h2>SecureVault Login Verification</h2><p>Your OTP is: <strong>"
                    + otp + "</strong></p><p>This is valid for 10 minutes.</p>", true);
            mailSender.send(message);
            return true;
        } catch (MessagingException | RuntimeException exception) {
            org.slf4j.LoggerFactory.getLogger(OtpMailService.class)
                    .error("Error sending email", exception);
            return false;
        }
    }
}
