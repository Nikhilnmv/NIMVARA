package com.nimvara.reward.controller;

import com.nimvara.reward.dto.RewardRedemptionView;
import com.nimvara.reward.model.Reward;
import com.nimvara.reward.model.RewardRedemption;
import com.nimvara.points.dto.PointsActivityView;
import com.nimvara.reward.service.PointsService;
import com.nimvara.reward.service.RewardService;
import com.nimvara.challenges.service.ChallengeEvaluationService;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Handles reward catalog and redemption operations.
 */
@Controller
@RequestMapping("/rewards")
@RequiredArgsConstructor
public class RewardController {

    private final RewardService rewardService;
    private final PointsService pointsService;
    private final com.nimvara.challenges.service.ChallengeEvaluationService challengeEvaluationService;
    private final UserRepository userRepository;

    private Long getUserId(Authentication auth) {
        UserEntity user = userRepository.findByEmail(auth.getName()).orElseThrow();
        return user.getId();
    }

    @GetMapping
    public String rewardsIndex(Authentication auth, Model model) {
        Long userId = getUserId(auth);

        // Get available points
        int availablePoints = pointsService.getAvailablePoints(userId);
        int totalEarned = pointsService.getTotalEarnedPoints(userId);
        int totalSpent = pointsService.getTotalSpentPoints(userId);

        // Get rewards catalog
        List<Reward> rewards = rewardService.listRewards();

        // Get recent redemptions
        List<RewardRedemptionView> recentRedemptions = rewardService.getRecentRedemptionViews(userId);
        List<PointsActivityView> recentPointsActivity = pointsService.getRecentActivity(userId);

        // Get challenges progress
        List<com.nimvara.challenges.dto.ChallengeProgressView> challenges = challengeEvaluationService.getActiveChallengesWithProgress(userId);

        model.addAttribute("availablePoints", availablePoints);
        model.addAttribute("totalEarned", totalEarned);
        model.addAttribute("totalSpent", totalSpent);
        model.addAttribute("rewards", rewards);
        model.addAttribute("recentRedemptions", recentRedemptions);
        model.addAttribute("recentPointsActivity", recentPointsActivity);
        model.addAttribute("challenges", challenges);
        model.addAttribute("pageTitle", "Rewards Catalog");

        return "rewards/index";
    }

    @GetMapping("/{rewardId}/confirm")
    public String confirmRedemption(@PathVariable Long rewardId,
                                   Authentication auth,
                                   Model model) {
        Long userId = getUserId(auth);

        Reward reward = rewardService.getRewardById(rewardId);
        int availablePoints = pointsService.getAvailablePoints(userId);

        model.addAttribute("reward", reward);
        model.addAttribute("availablePoints", availablePoints);
        model.addAttribute("canAfford", availablePoints >= reward.getPointsCost());
        model.addAttribute("pageTitle", "Confirm Redemption");

        return "rewards/confirm";
    }

    @PostMapping("/{rewardId}/redeem")
    public String redeemReward(@PathVariable Long rewardId,
                              Authentication auth,
                              RedirectAttributes redirectAttributes) {
        Long userId = getUserId(auth);

        try {
            RewardRedemption redemption = rewardService.redeemReward(userId, rewardId);
            Reward reward = rewardService.getRewardById(rewardId);

            redirectAttributes.addFlashAttribute("successMessage",
                String.format("🎉 Reward redeemed successfully! Your coupon code: %s", redemption.getCode()));
            redirectAttributes.addFlashAttribute("redemptionCode", redemption.getCode());
            redirectAttributes.addFlashAttribute("redeemedReward", reward.getName());

        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage",
                "Failed to redeem reward. Please try again.");
        }

        return "redirect:/rewards";
    }
}
