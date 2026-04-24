package com.nimvara.dashboard.dto;

import com.nimvara.focus.dto.FocusAnalyticsSummaryView;
import com.nimvara.focus.dto.FocusHistoryEntryView;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.workspace.dto.BoardCardView;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class DashboardView {
    private String studentName;
    private FocusAnalyticsSummaryView focusSummary;
    private FocusSession activeSession;
    private String activeSessionTargetTitle;
    private String activeSessionTargetPath;
    private List<BoardCardView> modules;
    private List<DashboardCourseSummaryView> enrolledCourses;
    private List<DashboardTimetableItemView> upcomingTimetable;
    private DashboardRewardChallengeSummaryView rewardsAndChallenges;
    private List<DashboardQuickActionView> quickActions;
    private List<FocusHistoryEntryView> recentSessions;
}
