package com.nimvara.account.controller;

import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.format.DateTimeFormatter;

@Controller
@RequestMapping("/account")
@RequiredArgsConstructor
@Slf4j
public class AccountController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping
    public String accountSettings(Model model, Principal principal) {
        UserEntity user = getAuthenticatedUser(principal);

        model.addAttribute("pageTitle", "Account Settings");
        model.addAttribute("user", user);
        model.addAttribute("memberSince", user.getCreatedAt() != null
                ? user.getCreatedAt().format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                : "Unknown");

        return "account/settings";
    }

    @PostMapping("/update-profile")
    public String updateProfile(@RequestParam("name") String name,
                                Principal principal,
                                RedirectAttributes redirectAttributes) {

        if (name == null || name.trim().isEmpty()) {
            redirectAttributes.addFlashAttribute("errorProfile", "Display name cannot be empty.");
            return "redirect:/account";
        }

        if (name.trim().length() > 100) {
            redirectAttributes.addFlashAttribute("errorProfile", "Display name must be under 100 characters.");
            return "redirect:/account";
        }

        UserEntity user = getAuthenticatedUser(principal);
        user.setName(name.trim());
        userRepository.save(user);

        log.info("User {} updated display name to '{}'", user.getEmail(), name.trim());
        redirectAttributes.addFlashAttribute("successProfile", "Profile updated successfully.");
        return "redirect:/account";
    }

    @PostMapping("/change-password")
    public String changePassword(@RequestParam("currentPassword") String currentPassword,
                                 @RequestParam("newPassword") String newPassword,
                                 @RequestParam("confirmPassword") String confirmPassword,
                                 Principal principal,
                                 RedirectAttributes redirectAttributes) {

        UserEntity user = getAuthenticatedUser(principal);

        // Validate current password
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            redirectAttributes.addFlashAttribute("errorPassword", "Current password is incorrect.");
            return "redirect:/account";
        }

        // Validate new password
        if (newPassword == null || newPassword.length() < 8) {
            redirectAttributes.addFlashAttribute("errorPassword", "New password must be at least 8 characters.");
            return "redirect:/account";
        }

        if (!newPassword.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute("errorPassword", "New passwords do not match.");
            return "redirect:/account";
        }

        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            redirectAttributes.addFlashAttribute("errorPassword", "New password must be different from your current password.");
            return "redirect:/account";
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        log.info("User {} changed their password", user.getEmail());
        redirectAttributes.addFlashAttribute("successPassword", "Password changed successfully.");
        return "redirect:/account";
    }

    private UserEntity getAuthenticatedUser(Principal principal) {
        return userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new RuntimeException("Authenticated user not found in database"));
    }
}
