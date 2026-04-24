package com.nimvara.admin.service;

import com.nimvara.admin.dto.AdminAnalyticsPageView;
import com.nimvara.admin.dto.AdminDashboardView;
import com.nimvara.analytics.dto.AdminAnalyticsSummaryView;
import com.nimvara.analytics.dto.AdminCourseAnalyticsView;
import com.nimvara.analytics.service.AdminAnalyticsService;
import com.nimvara.challenges.model.Challenge;
import com.nimvara.challenges.repository.ChallengeRepository;
import com.nimvara.courses.model.CoursePublishStatus;
import com.nimvara.reward.model.RedemptionStatus;
import com.nimvara.reward.model.Reward;
import com.nimvara.reward.repository.RewardRedemptionRepository;
import com.nimvara.reward.repository.RewardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Composition layer for admin-only pages.
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final AdminAnalyticsService adminAnalyticsService;
    private final RewardRepository rewardRepository;
    private final ChallengeRepository challengeRepository;
    private final RewardRedemptionRepository rewardRedemptionRepository;

    public AdminDashboardView getDashboardView() {
        List<AdminCourseAnalyticsView> courseAnalytics = adminAnalyticsService.getCourseAnalytics();
        AdminAnalyticsSummaryView summary = adminAnalyticsService.buildSummary(courseAnalytics);
        List<Reward> activeRewards = rewardRepository.findByActiveTrueOrderByPointsCostAsc();
        List<Challenge> activeChallenges = getActiveChallenges();

        return AdminDashboardView.builder()
                .summary(summary)
                .spotlightCourses(courseAnalytics.stream()
                        .sorted(Comparator.comparingLong(AdminCourseAnalyticsView::getEnrollmentCount).reversed()
                                .thenComparing(AdminCourseAnalyticsView::getAvgRating, Comparator.reverseOrder()))
                        .limit(3)
                        .toList())
                .publishingQueue(courseAnalytics.stream()
                        .filter(course -> course.getPublishStatus() != CoursePublishStatus.PUBLISHED)
                        .sorted(Comparator.comparing(AdminCourseAnalyticsView::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                        .limit(3)
                        .toList())
                .activeRewardsCount(activeRewards.size())
                .activeChallengesCount(activeChallenges.size())
                .successfulRedemptionsCount(rewardRedemptionRepository.countByStatus(RedemptionStatus.SUCCESS))
                .lowestRewardCost(activeRewards.isEmpty() ? null : activeRewards.get(0).getPointsCost())
                .featuredChallengeTitle(activeChallenges.isEmpty() ? null : activeChallenges.get(0).getTitle())
                .build();
    }

    public AdminAnalyticsPageView getAnalyticsPageView() {
        List<AdminCourseAnalyticsView> courseAnalytics = adminAnalyticsService.getCourseAnalytics();
        AdminAnalyticsSummaryView summary = adminAnalyticsService.buildSummary(courseAnalytics);
        List<Reward> activeRewards = rewardRepository.findByActiveTrueOrderByPointsCostAsc();
        List<Challenge> activeChallenges = getActiveChallenges();

        return AdminAnalyticsPageView.builder()
                .summary(summary)
                .courseAnalytics(courseAnalytics)
                .activeRewardsCount(activeRewards.size())
                .activeChallengesCount(activeChallenges.size())
                .successfulRedemptionsCount(rewardRedemptionRepository.countByStatus(RedemptionStatus.SUCCESS))
                .lowestRewardCost(activeRewards.isEmpty() ? null : activeRewards.get(0).getPointsCost())
                .featuredChallengeTitle(activeChallenges.isEmpty() ? null : activeChallenges.get(0).getTitle())
                .build();
    }

    private List<Challenge> getActiveChallenges() {
        LocalDateTime now = LocalDateTime.now();
        return challengeRepository.findByActiveTrueAndStartsAtLessThanEqualAndEndsAtGreaterThanEqualOrderByCreatedAtDesc(now, now);
    }
}
