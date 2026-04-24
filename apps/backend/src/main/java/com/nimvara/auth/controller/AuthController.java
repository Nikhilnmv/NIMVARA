package com.nimvara.auth.controller;

import com.nimvara.auth.dto.SignupRequest;
import com.nimvara.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @GetMapping("/signup")
    public String signupPage(Model model) {
        model.addAttribute("signupRequest", new SignupRequest());
        return "signup";
    }

    @PostMapping("/signup")
    public String processSignup(@ModelAttribute SignupRequest request, Model model, RedirectAttributes redirectAttributes) {
        System.out.println("Processing signup for email: '" + request.getEmail() + "'");
        boolean exists = userService.emailExists(request.getEmail());
        System.out.println("Does email exist in DB according to check? " + exists);

        if (exists) {
            model.addAttribute("error", "Email already exists.");
            return "signup";
        }
        
        userService.createUser(request);
        redirectAttributes.addFlashAttribute("email", request.getEmail());
        return "redirect:/verification-sent";
    }

    @GetMapping("/verification-sent")
    public String verificationSentPage() {
        return "auth/verification-sent";
    }
}
