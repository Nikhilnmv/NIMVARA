package com.nimvara.admin.dto;

import com.nimvara.analytics.dto.AdminAnalyticsSummaryView;
import com.nimvara.analytics.dto.AdminCourseAnalyticsView;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * View model for the admin analytics screen.
 */
@Data
@Builder
public class AdminAnalyticsPageView {

    private AdminAnalyticsSummaryView summary;
    private List<AdminCourseAnalyticsView> courseAnalytics;

    private long activeRewardsCount;
    private long activeChallengesCount;
    private long successfulRedemptionsCount;
    private Integer lowestRewardCost;
    private String featuredChallengeTitle;
}
