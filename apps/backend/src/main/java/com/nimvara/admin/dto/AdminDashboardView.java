package com.nimvara.admin.dto;

import com.nimvara.analytics.dto.AdminAnalyticsSummaryView;
import com.nimvara.analytics.dto.AdminCourseAnalyticsView;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Composite admin landing-page view model.
 */
@Data
@Builder
public class AdminDashboardView {

    private AdminAnalyticsSummaryView summary;
    private List<AdminCourseAnalyticsView> spotlightCourses;
    private List<AdminCourseAnalyticsView> publishingQueue;

    private long activeRewardsCount;
    private long activeChallengesCount;
    private long successfulRedemptionsCount;
    private Integer lowestRewardCost;
    private String featuredChallengeTitle;
}
