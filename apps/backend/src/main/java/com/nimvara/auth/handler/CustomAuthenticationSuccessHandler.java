package com.nimvara.auth.handler;

import com.nimvara.consent.service.ConsentPolicy;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.model.UserRole;
import com.nimvara.user.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class CustomAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private final ConsentPolicy consentPolicy;
    private final UserRepository userRepository;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {

        String email = authentication.getName();
        UserEntity user = userRepository.findByEmail(email).orElse(null);

        if (user == null) {
            response.sendRedirect("/login?error=true");
            return;
        }

        // Admin users go to the admin portal
        if (user.getRole() == UserRole.ADMIN) {
            response.sendRedirect("/admin");
            return;
        }

        // Student consent check
        if (consentPolicy.isConsentRequired(user) && !user.getParentalConsentApproved()) {
            response.sendRedirect("/consent");
        } else {
            response.sendRedirect("/dashboard");
        }
    }
}
