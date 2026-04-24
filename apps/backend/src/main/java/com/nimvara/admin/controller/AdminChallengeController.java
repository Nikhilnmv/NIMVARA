package com.nimvara.admin.controller;

import com.nimvara.admin.dto.ChallengeForm;
import com.nimvara.admin.service.AdminChallengeService;
import com.nimvara.challenges.model.ChallengeType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/challenges")
@RequiredArgsConstructor
public class AdminChallengeController {

    private final AdminChallengeService adminChallengeService;

    @GetMapping
    public String listChallenges(Model model) {
        model.addAttribute("challenges", adminChallengeService.listChallenges());
        return "admin/challenges/index";
    }

    @GetMapping("/new")
    public String newChallengeForm(Model model) {
        model.addAttribute("challengeForm", adminChallengeService.newForm());
        populateSharedModel(model, true, null);
        return "admin/challenges/form";
    }

    @PostMapping
    public String createChallenge(@Valid @ModelAttribute("challengeForm") ChallengeForm challengeForm,
                                  BindingResult bindingResult,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        adminChallengeService.validate(challengeForm, bindingResult);
        if (bindingResult.hasErrors()) {
            populateSharedModel(model, true, null);
            return "admin/challenges/form";
        }
        adminChallengeService.createChallenge(challengeForm);
        redirectAttributes.addFlashAttribute("successMessage", "Challenge created successfully.");
        return "redirect:/admin/challenges";
    }

    @GetMapping("/{id}/edit")
    public String editChallengeForm(@PathVariable Long id, Model model) {
        model.addAttribute("challengeForm", adminChallengeService.toForm(adminChallengeService.getChallenge(id)));
        populateSharedModel(model, false, id);
        return "admin/challenges/form";
    }

    @PostMapping("/{id}")
    public String updateChallenge(@PathVariable Long id,
                                  @Valid @ModelAttribute("challengeForm") ChallengeForm challengeForm,
                                  BindingResult bindingResult,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        adminChallengeService.validate(challengeForm, bindingResult);
        if (bindingResult.hasErrors()) {
            populateSharedModel(model, false, id);
            return "admin/challenges/form";
        }
        adminChallengeService.updateChallenge(id, challengeForm);
        redirectAttributes.addFlashAttribute("successMessage", "Challenge updated successfully.");
        return "redirect:/admin/challenges";
    }

    @PostMapping("/{id}/archive")
    public String archiveChallenge(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        adminChallengeService.archiveChallenge(id);
        redirectAttributes.addFlashAttribute("successMessage", "Challenge archived successfully.");
        return "redirect:/admin/challenges";
    }

    private void populateSharedModel(Model model, boolean creating, Long challengeId) {
        model.addAttribute("challengeTypes", ChallengeType.values());
        model.addAttribute("isCreate", creating);
        model.addAttribute("challengeId", challengeId);
    }
}
