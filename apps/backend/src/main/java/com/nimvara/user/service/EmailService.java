package com.nimvara.user.service;

import com.nimvara.user.model.UserEntity;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Service for sending emails via SMTP (Gmail).
 * Enable with: app.email.mode=smtp
 */
@Service
@ConditionalOnProperty(name = "app.email.mode", havingValue = "smtp")
@RequiredArgsConstructor
@Slf4j
public class EmailService implements EmailServiceInterface {

    private final JavaMailSender mailSender;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.mail.from}")
    private String fromEmail;

    /**
     * Send verification email to user with token link.
     */
    public void sendVerificationEmail(UserEntity user, String token) {
        sendVerificationEmail(user, token, false);
    }

    /**
     * Send verification email to user with token link.
     * @param isResend true if this is a resend request
     */
    public void sendVerificationEmail(UserEntity user, String token, boolean isResend) {
        String verificationLink = baseUrl + "/verify-email?token=" + token;
        String subject = isResend ? "Nimvara Email Verification — New Link" : "Verify Your Nimvara Account";
        String body = buildVerificationEmailContent(user.getName(), verificationLink, isResend);

        try {
            sendEmail(user.getEmail(), subject, body);
            log.info("✅ Verification email {} to: {}", isResend ? "resent" : "sent", user.getEmail());
        } catch (MessagingException e) {
            log.error("❌ Failed to send verification email to: {}. Error: {}", user.getEmail(), e.getMessage());
            
            // Check for common authentication errors
            if (e.getMessage() != null) {
                if (e.getMessage().contains("Authentication failed") || e.getMessage().contains("Username and Password not accepted")) {
                    log.error("🔐 Gmail authentication failed. Please check:");
                    log.error("   1. Are you using an App Password (not regular password)?");
                    log.error("   2. Is 2-Step Verification enabled on Gmail?");
                    log.error("   3. Generate App Password at: https://myaccount.google.com/apppasswords");
                    log.error("   4. Update MAIL_PASSWORD in .env file");
                } else if (e.getMessage().contains("Connection timed out")) {
                    log.error("🌐 Connection timeout. Check your internet connection or firewall settings.");
                }
            }
            
            throw new RuntimeException("Failed to send verification email. Check logs for details.", e);
        }
    }

    /**
     * Build HTML email content for verification.
     */
    private String buildVerificationEmailContent(String userName, String verificationLink) {
        return buildVerificationEmailContent(userName, verificationLink, false);
    }

    /**
     * Build HTML email content for verification.
     * @param isResend true if this is a resend request
     */
    private String buildVerificationEmailContent(String userName, String verificationLink, boolean isResend) {
        String resendNotice = isResend ? 
            "<div class='warning'><strong>⚠️ New Verification Link:</strong> This is a new verification link. All previous verification links have been invalidated for security.</div>" : 
            "";
        
        return """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <style>
                    * { margin: 0; padding: 0; box-sizing: border-box; }
                    body { 
                        font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif;
                        line-height: 1.6; 
                        color: #1f2937; 
                        background-color: #f3f4f6;
                        padding: 20px;
                    }
                    .email-wrapper { 
                        max-width: 600px; 
                        margin: 0 auto; 
                        background: white;
                        border-radius: 12px;
                        overflow: hidden;
                        box-shadow: 0 4px 6px rgba(0, 0, 0, 0.1);
                    }
                    .header { 
                        background: linear-gradient(135deg, #4F46E5 0%%, #7C3AED 100%%); 
                        color: white; 
                        padding: 40px 30px; 
                        text-align: center; 
                    }
                    .header h1 { 
                        font-size: 28px; 
                        font-weight: 700; 
                        margin-bottom: 8px;
                        letter-spacing: -0.5px;
                    }
                    .header p { 
                        font-size: 16px; 
                        opacity: 0.95;
                        margin: 0;
                    }
                    .content { 
                        padding: 40px 30px; 
                        background: white;
                    }
                    .content p { 
                        margin-bottom: 16px; 
                        color: #374151;
                        font-size: 15px;
                    }
                    .greeting { 
                        font-size: 18px; 
                        font-weight: 600; 
                        color: #111827;
                        margin-bottom: 20px;
                    }
                    .button-container { 
                        text-align: center; 
                        margin: 32px 0;
                    }
                    .button { 
                        display: inline-block; 
                        background: linear-gradient(135deg, #4F46E5 0%%, #7C3AED 100%%);
                        color: white !important; 
                        padding: 16px 40px; 
                        text-decoration: none; 
                        border-radius: 8px; 
                        font-weight: 600;
                        font-size: 16px;
                        box-shadow: 0 4px 12px rgba(79, 70, 229, 0.3);
                        transition: transform 0.2s;
                    }
                    .button:hover { 
                        transform: translateY(-2px);
                        box-shadow: 0 6px 16px rgba(79, 70, 229, 0.4);
                    }
                    .link-box { 
                        background: #f9fafb; 
                        border: 1px solid #e5e7eb;
                        border-radius: 8px;
                        padding: 16px; 
                        margin: 24px 0;
                        word-break: break-all; 
                        font-size: 13px;
                        color: #6b7280;
                        font-family: 'Courier New', monospace;
                    }
                    .warning { 
                        background: #fef3c7; 
                        border-left: 4px solid #f59e0b; 
                        padding: 16px; 
                        margin: 24px 0;
                        border-radius: 4px;
                    }
                    .warning strong { 
                        color: #92400e;
                        display: block;
                        margin-bottom: 4px;
                    }
                    .info-box {
                        background: #eff6ff;
                        border-left: 4px solid #3b82f6;
                        padding: 16px;
                        margin: 24px 0;
                        border-radius: 4px;
                    }
                    .info-box strong {
                        color: #1e40af;
                        display: block;
                        margin-bottom: 4px;
                    }
                    .footer { 
                        background: #f9fafb;
                        padding: 30px; 
                        text-align: center; 
                        border-top: 1px solid #e5e7eb;
                    }
                    .footer p { 
                        color: #6b7280; 
                        font-size: 13px;
                        margin: 8px 0;
                    }
                    .footer a {
                        color: #4F46E5;
                        text-decoration: none;
                    }
                    .divider {
                        height: 1px;
                        background: #e5e7eb;
                        margin: 24px 0;
                    }
                </style>
            </head>
            <body>
                <div class="email-wrapper">
                    <div class="header">
                        <h1>🎓 Welcome to Nimvara</h1>
                        <p>Smart Adaptive Learning Platform</p>
                    </div>
                    <div class="content">
                        <p class="greeting">Hi %s,</p>
                        <p>%s</p>
                        %s
                        <p>To complete your registration and unlock your personalized learning dashboard, please verify your email address by clicking the button below:</p>
                        <div class="button-container">
                            <a href="%s" class="button">Verify Email Address</a>
                        </div>
                        <p style="text-align: center; color: #6b7280; font-size: 14px;">Or copy and paste this link into your browser:</p>
                        <div class="link-box">%s</div>
                        <div class="info-box">
                            <strong>⏰ Important:</strong>
                            This verification link will expire in 24 hours for security purposes.
                        </div>
                        <div class="divider"></div>
                        <p style="font-size: 14px; color: #6b7280;">If you didn't create an account with Nimvara, you can safely ignore this email. No account will be created without verification.</p>
                        <p style="margin-top: 24px;">Happy learning!<br><strong>The Nimvara Team</strong></p>
                    </div>
                    <div class="footer">
                        <p><strong>© 2024 Nimvara</strong> - Smart Adaptive Learning Platform</p>
                        <p>This is an automated email. Please do not reply to this message.</p>
                        <p>Need help? Contact us at <a href="mailto:support@nimvara.com">support@nimvara.com</a></p>
                    </div>
                </div>
            </body>
            </html>
            """.formatted(
                userName, 
                isResend ? "You requested a new verification link for your Nimvara account." : "Thank you for signing up for Nimvara! We're excited to have you join our learning community.",
                resendNotice,
                verificationLink, 
                verificationLink
            );
    }

    /**
     * Send HTML email.
     */
    private void sendEmail(String to, String subject, String htmlBody) throws MessagingException {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

        helper.setFrom(fromEmail);
        helper.setTo(to);
        helper.setSubject(subject);
        helper.setText(htmlBody, true); // true = HTML

        mailSender.send(message);
    }
}
