package com.nimvara.admin.controller;

import com.nimvara.admin.dto.RewardForm;
import com.nimvara.admin.service.AdminRewardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/rewards")
@RequiredArgsConstructor
public class AdminRewardController {

    private final AdminRewardService adminRewardService;

    @GetMapping
    public String listRewards(Model model) {
        model.addAttribute("rewards", adminRewardService.listRewards());
        return "admin/rewards/index";
    }

    @GetMapping("/new")
    public String newRewardForm(Model model) {
        model.addAttribute("rewardForm", adminRewardService.newForm());
        model.addAttribute("isCreate", true);
        return "admin/rewards/form";
    }

    @PostMapping
    public String createReward(@Valid @ModelAttribute("rewardForm") RewardForm rewardForm,
                               BindingResult bindingResult,
                               Model model,
                               RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("isCreate", true);
            return "admin/rewards/form";
        }
        adminRewardService.createReward(rewardForm);
        redirectAttributes.addFlashAttribute("successMessage", "Reward created successfully.");
        return "redirect:/admin/rewards";
    }

    @GetMapping("/{id}/edit")
    public String editRewardForm(@PathVariable Long id, Model model) {
        model.addAttribute("rewardForm", adminRewardService.toForm(adminRewardService.getReward(id)));
        model.addAttribute("isCreate", false);
        model.addAttribute("rewardId", id);
        return "admin/rewards/form";
    }

    @PostMapping("/{id}")
    public String updateReward(@PathVariable Long id,
                               @Valid @ModelAttribute("rewardForm") RewardForm rewardForm,
                               BindingResult bindingResult,
                               Model model,
                               RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("isCreate", false);
            model.addAttribute("rewardId", id);
            return "admin/rewards/form";
        }
        adminRewardService.updateReward(id, rewardForm);
        redirectAttributes.addFlashAttribute("successMessage", "Reward updated successfully.");
        return "redirect:/admin/rewards";
    }

    @PostMapping("/{id}/deactivate")
    public String deactivateReward(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        adminRewardService.deactivateReward(id);
        redirectAttributes.addFlashAttribute("successMessage", "Reward deactivated successfully.");
        return "redirect:/admin/rewards";
    }
}
