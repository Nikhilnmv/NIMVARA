package com.nimvara.consent.service;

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
 * SMTP email service for parental consent verification codes.
 * Active when app.email.mode=smtp.
 */
@Service("consentSmtpEmailService")
@ConditionalOnProperty(name = "app.email.mode", havingValue = "smtp")
@RequiredArgsConstructor
@Slf4j
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String fromEmail;

    @Override
    public void sendVerificationCode(String toEmail, String code) {
        String subject = "Nimvara — Parental Consent Verification Code";
        String body = buildEmailContent(code);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(body, true);

            mailSender.send(message);
            log.info("✅ Parental consent verification code sent to: {}", toEmail);
        } catch (MessagingException e) {
            log.error("❌ Failed to send parental consent email to: {}. Error: {}", toEmail, e.getMessage());
            throw new RuntimeException("Failed to send parental consent verification email.", e);
        }
    }

    private String buildEmailContent(String code) {
        return """
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <style>
                    * { margin: 0; padding: 0; box-sizing: border-box; }
                    body {
                        font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Arial, sans-serif;
                        line-height: 1.6; color: #1f2937; background-color: #f3f4f6; padding: 20px;
                    }
                    .wrapper {
                        max-width: 520px; margin: 0 auto; background: white;
                        border-radius: 12px; overflow: hidden;
                        box-shadow: 0 4px 6px rgba(0,0,0,0.1);
                    }
                    .header {
                        background: linear-gradient(135deg, #4F46E5 0%%, #7C3AED 100%%);
                        color: white; padding: 32px 24px; text-align: center;
                    }
                    .header h1 { font-size: 22px; font-weight: 700; }
                    .header p { font-size: 14px; opacity: 0.9; margin-top: 4px; }
                    .content { padding: 32px 24px; }
                    .content p { margin-bottom: 16px; font-size: 15px; color: #374151; }
                    .code-box {
                        text-align: center; margin: 24px 0; padding: 20px;
                        background: #f0fdf4; border: 2px dashed #22c55e;
                        border-radius: 8px;
                    }
                    .code-box .code {
                        font-size: 36px; font-weight: 800; letter-spacing: 8px;
                        color: #15803d; font-family: 'Courier New', monospace;
                    }
                    .code-box .label {
                        font-size: 12px; color: #6b7280; margin-top: 8px;
                        text-transform: uppercase; letter-spacing: 1px;
                    }
                    .warning {
                        background: #fef3c7; border-left: 4px solid #f59e0b;
                        padding: 12px 16px; margin: 20px 0; border-radius: 4px;
                        font-size: 13px; color: #92400e;
                    }
                    .footer {
                        background: #f9fafb; padding: 20px 24px; text-align: center;
                        border-top: 1px solid #e5e7eb; font-size: 12px; color: #9ca3af;
                    }
                </style>
            </head>
            <body>
                <div class="wrapper">
                    <div class="header">
                        <h1>🔒 Parental Consent</h1>
                        <p>Nimvara — Smart Adaptive Learning Platform</p>
                    </div>
                    <div class="content">
                        <p>A student has requested your parental consent to use Nimvara. Please use the verification code below to approve their account:</p>
                        <div class="code-box">
                            <div class="code">%s</div>
                            <div class="label">Verification Code</div>
                        </div>
                        <div class="warning">
                            ⏰ This code expires in <strong>15 minutes</strong>. If you did not expect this request, you can safely ignore this email.
                        </div>
                        <p style="font-size: 13px; color: #6b7280;">Enter this code on the verification page shown on the student's device.</p>
                    </div>
                    <div class="footer">
                        © 2024 Nimvara — This is an automated email. Do not reply.
                    </div>
                </div>
            </body>
            </html>
            """.formatted(code);
    }
}
