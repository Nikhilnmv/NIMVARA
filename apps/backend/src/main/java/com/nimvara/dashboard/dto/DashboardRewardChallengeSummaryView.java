package com.nimvara.dashboard.dto;

import com.nimvara.reward.dto.RewardRedemptionView;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class DashboardRewardChallengeSummaryView {
    private Integer pointsBalance;
    private Integer totalPointsEarned;
    private Integer redeemableRewardsCount;
    private String featuredRewardName;
    private Integer featuredRewardCost;
    private Boolean featuredRewardAffordable;
    private Integer activeChallengesCount;
    private Integer completedChallengesCount;
    private String featuredChallengeTitle;
    private Integer featuredChallengeRewardPoints;
    private Boolean featuredChallengeCompleted;
    private List<RewardRedemptionView> recentRedemptions;
}
