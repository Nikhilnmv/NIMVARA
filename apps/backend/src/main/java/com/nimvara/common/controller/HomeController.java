package com.nimvara.common.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Handles the public landing page of the Nimvara platform.
 */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("title", "Nimvara MVP");
        model.addAttribute("subtitle", "Smart Adaptive Learning Platform");
        model.addAttribute("status", "Spring Boot Web MVP Running");
        return "index";
    }
}
