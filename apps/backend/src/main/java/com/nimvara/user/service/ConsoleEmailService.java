package com.nimvara.user.service;

import com.nimvara.user.model.UserEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Console-based email service for MVP/testing.
 * Prints emails to console instead of sending via SMTP.
 * Enable with: app.email.mode=console
 */
@Service("userConsoleEmailService")
@ConditionalOnProperty(name = "app.email.mode", havingValue = "console")
@RequiredArgsConstructor
@Slf4j
public class ConsoleEmailService implements EmailServiceInterface {

    @Value("${app.base-url}")
    private String baseUrl;

    @Override
    public void sendVerificationEmail(UserEntity user, String token) {
        sendVerificationEmail(user, token, false);
    }

    @Override
    public void sendVerificationEmail(UserEntity user, String token, boolean isResend) {
        String verificationLink = baseUrl + "/verify-email?token=" + token;
        
        System.out.println("\n========================================================");
        System.out.println("  📧 EMAIL VERIFICATION " + (isResend ? "(RESEND)" : ""));
        System.out.println("========================================================");
        System.out.println("  To: " + user.getEmail());
        System.out.println("  Subject: " + (isResend ? "Nimvara Email Verification — New Link" : "Verify Your Nimvara Account"));
        System.out.println("  ");
        System.out.println("  Hi " + user.getName() + ",");
        System.out.println("  ");
        if (isResend) {
            System.out.println("  You requested a new verification link.");
            System.out.println("  ⚠️  Previous links are no longer valid.");
            System.out.println("  ");
        } else {
            System.out.println("  Thank you for signing up for Nimvara!");
            System.out.println("  ");
        }
        System.out.println("  Click the link below to verify your email:");
        System.out.println("  ");
        System.out.println("  🔗 " + verificationLink);
        System.out.println("  ");
        System.out.println("  ⏰ Link expires in 24 hours");
        System.out.println("========================================================\n");
        
        log.info("Console verification email {} for: {}", isResend ? "resent" : "sent", user.getEmail());
    }
}
