package com.nimvara.focus.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class FocusAnalyticsSummaryView {
    private Integer totalFocusMinutes;
    private Integer weeklyFocusMinutes;
    private Double averageSessionMinutes;
    private Double averageEngagementToday;
    private Long currentStreakDays;
    private Integer completedSessionCount;
    private List<FocusDailyTotalView> dailyTotals;
}
