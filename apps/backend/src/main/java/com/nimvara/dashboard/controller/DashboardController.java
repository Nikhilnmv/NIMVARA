package com.nimvara.dashboard.controller;

import com.nimvara.dashboard.dto.DashboardView;
import com.nimvara.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return "redirect:/login";
        }

        // Admin users should use the admin portal, not the student dashboard
        if (authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"))) {
            return "redirect:/admin";
        }

        String email = authentication.getName();
        DashboardView dashboardView = dashboardService.getDashboardData(email);
        
        model.addAttribute("dashboard", dashboardView);
        model.addAttribute("pageTitle", "Dashboard");
        
        return "dashboard";
    }
}
