package com.nimvara.admin.controller;

import com.nimvara.admin.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Handles admin overview and analytics pages.
 */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping
    public String adminDashboard(Model model) {
        model.addAttribute("dashboard", adminService.getDashboardView());
        model.addAttribute("pageTitle", "Admin Overview");
        return "admin/dashboard";
    }

    @GetMapping("/analytics")
    public String adminAnalytics(Model model) {
        model.addAttribute("analytics", adminService.getAnalyticsPageView());
        model.addAttribute("pageTitle", "Admin Analytics");
        return "admin/analytics";
    }
}
