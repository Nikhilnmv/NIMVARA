package com.nimvara.auth.controller;

import com.nimvara.user.model.EmailVerificationToken;
import com.nimvara.user.service.EmailVerificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

/**
 * Controller for email verification flow.
 */
@Controller
@RequiredArgsConstructor
@Slf4j
public class EmailVerificationController {

    private final EmailVerificationService emailVerificationService;

    /**
     * Handle email verification link click.
     * Validates token and enables user account if valid.
     */
    @GetMapping("/verify-email")
    public String verifyEmail(@RequestParam("token") String token, 
                              Model model, 
                              RedirectAttributes redirectAttributes) {
        
        log.info("Email verification attempt with token: {}", token.substring(0, Math.min(8, token.length())) + "...");
        
        // Validate token
        Optional<EmailVerificationToken> tokenOpt = emailVerificationService.validateToken(token);
        
        if (tokenOpt.isEmpty()) {
            log.warn("Invalid or expired token: {}", token);
            return "redirect:/verify-error?reason=invalid";
        }
        
        EmailVerificationToken verificationToken = tokenOpt.get();
        
        // Check if already used
        if (verificationToken.getIsUsed()) {
            log.warn("Token already used: {}", token);
            return "redirect:/verify-error?reason=used";
        }
        
        // Check if expired
        if (verificationToken.isExpired()) {
            log.warn("Token expired: {}", token);
            model.addAttribute("email", verificationToken.getUser().getEmail());
            return "redirect:/verify-expired";
        }
        
        // Mark token as used and enable user
        try {
            emailVerificationService.markTokenAsUsedAndEnableUser(verificationToken);
            log.info("✅ User {} verified successfully", verificationToken.getUser().getEmail());
            
            redirectAttributes.addFlashAttribute("email", verificationToken.getUser().getEmail());
            return "redirect:/verify-success";
            
        } catch (Exception e) {
            log.error("❌ Error enabling user account: {}", e.getMessage(), e);
            log.error("   Token ID: {}, User ID: {}", verificationToken.getId(), 
                     verificationToken.getUser() != null ? verificationToken.getUser().getId() : "null");
            return "redirect:/verify-error?reason=system";
        }
    }
    
    /**
     * Show verification success page.
     */
    @GetMapping("/verify-success")
    public String verifySuccess() {
        return "auth/verify-success";
    }
    
    /**
     * Show verification error page.
     */
    @GetMapping("/verify-error")
    public String verifyError(@RequestParam(value = "reason", required = false) String reason, Model model) {
        model.addAttribute("reason", reason);
        return "auth/verify-error";
    }
    
    /**
     * Show verification expired page.
     */
    @GetMapping("/verify-expired")
    public String verifyExpired() {
        return "auth/verify-expired";
    }
    
    /**
     * Show resend verification page.
     */
    @GetMapping("/resend-verification")
    public String resendVerificationPage() {
        return "auth/resend-verification";
    }
    
    /**
     * Handle resend verification email request.
     */
    @PostMapping("/resend-verification")
    public String resendVerification(@RequestParam("email") String email,
                                     RedirectAttributes redirectAttributes,
                                     Model model) {
        
        log.info("Resend verification request for email: {}", email);
        
        try {
            boolean sent = emailVerificationService.resendVerificationEmail(email);
            
            if (sent) {
                redirectAttributes.addFlashAttribute("success", true);
                redirectAttributes.addFlashAttribute("resent", true);
                redirectAttributes.addFlashAttribute("email", email);
                return "redirect:/verification-sent";
            } else {
                model.addAttribute("error", "Email not found or account already verified. Try logging in.");
                model.addAttribute("email", email);
                return "auth/resend-verification";
            }
            
        } catch (IllegalStateException e) {
            // Rate limit exceeded
            log.warn("Rate limit exceeded for email: {}", email);
            model.addAttribute("error", e.getMessage());
            model.addAttribute("email", email);
            return "auth/resend-verification";
            
        } catch (Exception e) {
            log.error("Error resending verification email", e);
            model.addAttribute("error", "Failed to send verification email. Please try again later.");
            model.addAttribute("email", email);
            return "auth/resend-verification";
        }
    }
}
