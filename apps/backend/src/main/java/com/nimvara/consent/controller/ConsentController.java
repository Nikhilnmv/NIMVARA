package com.nimvara.consent.controller;

import com.nimvara.consent.service.ConsentPolicy;
import com.nimvara.consent.service.ParentalConsentService;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/consent")
@RequiredArgsConstructor
public class ConsentController {

    private final ParentalConsentService consentService;
    private final ConsentPolicy consentPolicy;
    private final UserRepository userRepository;

    @GetMapping
    public String consentPage(Authentication auth, Model model) {
        UserEntity user = getUserFromAuth(auth);
        
        model.addAttribute("user", user);
        model.addAttribute("ageThreshold", consentPolicy.requiredAgeThreshold(user.getJurisdiction()));
        
        return "consent/index";
    }

    @PostMapping("/request")
    public String requestConsent(
            Authentication auth,
            @RequestParam String parentEmail,
            RedirectAttributes redirectAttributes) {
        
        UserEntity user = getUserFromAuth(auth);
        
        if (!consentPolicy.isConsentRequired(user)) {
            redirectAttributes.addFlashAttribute("error", "Consent not required for your age.");
            return "redirect:/dashboard";
        }
        
        consentService.createRequest(user.getId(), parentEmail);
        redirectAttributes.addFlashAttribute("parentEmail", parentEmail);
        
        return "redirect:/consent/verify";
    }

    @GetMapping("/verify")
    public String verifyPage(Model model) {
        return "consent/verify";
    }

    @PostMapping("/verify")
    public String verifyCode(
            Authentication auth,
            @RequestParam String code,
            RedirectAttributes redirectAttributes) {
        
        UserEntity user = getUserFromAuth(auth);
        
        boolean verified = consentService.verifyCode(user.getId(), code);
        
        if (verified) {
            redirectAttributes.addFlashAttribute("success", "Parental consent verified! You can now access the platform.");
            return "redirect:/dashboard";
        } else {
            redirectAttributes.addFlashAttribute("error", "Invalid or expired verification code. Please try again.");
            return "redirect:/consent/verify";
        }
    }

    private UserEntity getUserFromAuth(Authentication auth) {
        String email = auth.getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("User not found"));
    }
}
