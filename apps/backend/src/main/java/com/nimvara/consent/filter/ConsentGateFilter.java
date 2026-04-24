package com.nimvara.consent.filter;

import com.nimvara.consent.service.ConsentPolicy;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ConsentGateFilter extends OncePerRequestFilter {

    private final ConsentPolicy consentPolicy;
    private final UserRepository userRepository;

    private static final List<String> ALLOWED_PATHS = List.of(
            "/login",
            "/signup",
            "/logout",
            "/consent",
            "/error",
            "/css/",
            "/js/",
            "/images/"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();

        // Allow public paths
        if (isAllowedPath(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        // Check if user is authenticated
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            filterChain.doFilter(request, response);
            return;
        }

        // Load user entity
        String email = auth.getName();
        UserEntity user = userRepository.findByEmail(email).orElse(null);

        if (user == null) {
            filterChain.doFilter(request, response);
            return;
        }

        // Check consent requirement
        if (consentPolicy.isConsentRequired(user) && !user.getParentalConsentApproved()) {
            response.sendRedirect("/consent");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isAllowedPath(String path) {
        return ALLOWED_PATHS.stream().anyMatch(path::startsWith);
    }
}
