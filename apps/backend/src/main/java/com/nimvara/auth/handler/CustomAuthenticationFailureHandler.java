package com.nimvara.auth.handler;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Custom authentication failure handler to provide specific error messages
 * for different authentication failures (disabled account, bad credentials, etc.)
 */
@Component
@Slf4j
public class CustomAuthenticationFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException, ServletException {
        
        String redirectUrl;
        
        if (exception instanceof DisabledException) {
            log.warn("Login attempt for disabled account: {}", request.getParameter("email"));
            redirectUrl = "/login?disabled";
        } else {
            log.warn("Login failed for user: {}", request.getParameter("email"));
            redirectUrl = "/login?error";
        }
        
        getRedirectStrategy().sendRedirect(request, response, redirectUrl);
    }
}
