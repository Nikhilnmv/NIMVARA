package com.nimvara.dashboard;

import com.nimvara.challenges.model.Challenge;
import com.nimvara.challenges.model.ChallengeType;
import com.nimvara.challenges.repository.ChallengeCompletionRepository;
import com.nimvara.challenges.repository.ChallengeRepository;
import com.nimvara.courses.model.Course;
import com.nimvara.courses.model.CourseAssignmentSubmission;
import com.nimvara.courses.model.CourseAssignmentSubmissionStatus;
import com.nimvara.courses.model.CourseEnrollment;
import com.nimvara.courses.model.CourseSection;
import com.nimvara.courses.repository.CourseAssignmentRepository;
import com.nimvara.courses.repository.CourseAssignmentSubmissionRepository;
import com.nimvara.courses.repository.CourseEnrollmentRepository;
import com.nimvara.courses.repository.CourseLessonProgressRepository;
import com.nimvara.courses.repository.CourseLessonRepository;
import com.nimvara.courses.repository.CourseRepository;
import com.nimvara.courses.repository.CourseSectionRepository;
import com.nimvara.dashboard.dto.DashboardView;
import com.nimvara.dashboard.service.DashboardService;
import com.nimvara.focus.dto.FocusAnalyticsSummaryView;
import com.nimvara.focus.dto.FocusHistoryEntryView;
import com.nimvara.focus.dto.FocusTargetView;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.repository.FocusSessionRepository;
import com.nimvara.focus.service.FocusAnalyticsService;
import com.nimvara.focus.service.FocusTargetResolver;
import com.nimvara.reward.dto.RewardRedemptionView;
import com.nimvara.reward.model.RedemptionStatus;
import com.nimvara.reward.model.Reward;
import com.nimvara.reward.repository.RewardRepository;
import com.nimvara.reward.service.PointsService;
import com.nimvara.reward.service.RewardService;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import com.nimvara.workspace.dto.BoardCardView;
import com.nimvara.workspace.model.TimetableEntry;
import com.nimvara.workspace.model.TimetableEntryType;
import com.nimvara.workspace.service.WorkspaceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTests {

    @Mock
    private UserRepository userRepository;
    @Mock
    private FocusSessionRepository focusSessionRepository;
    @Mock
    private PointsService pointsService;
    @Mock
    private WorkspaceService workspaceService;
    @Mock
    private FocusAnalyticsService focusAnalyticsService;
    @Mock
    private FocusTargetResolver focusTargetResolver;
    @Mock
    private CourseEnrollmentRepository courseEnrollmentRepository;
    @Mock
    private CourseRepository courseRepository;
    @Mock
    private CourseSectionRepository courseSectionRepository;
    @Mock
    private CourseLessonRepository courseLessonRepository;
    @Mock
    private CourseLessonProgressRepository courseLessonProgressRepository;
    @Mock
    private CourseAssignmentRepository courseAssignmentRepository;
    @Mock
    private CourseAssignmentSubmissionRepository courseAssignmentSubmissionRepository;
    @Mock
    private RewardRepository rewardRepository;
    @Mock
    private RewardService rewardService;
    @Mock
    private ChallengeRepository challengeRepository;
    @Mock
    private ChallengeCompletionRepository challengeCompletionRepository;

    @InjectMocks
    private DashboardService dashboardService;

    @Test
    void testDashboardAggregatesRealSections() {
        UserEntity user = UserEntity.builder().id(100L).email("student@nimvara.app").name("Student").build();
        FocusSession activeSession = FocusSession.builder()
                .id(10L)
                .userId(100L)
                .contextType(FocusContextType.WORKSPACE)
                .workspaceModuleId(1L)
                .startedAt(LocalDateTime.now().minusMinutes(20))
                .build();
        FocusAnalyticsSummaryView focusSummary = FocusAnalyticsSummaryView.builder()
                .totalFocusMinutes(120)
                .weeklyFocusMinutes(90)
                .averageSessionMinutes(30.0)
                .averageEngagementToday(88.0)
                .currentStreakDays(3L)
                .completedSessionCount(4)
                .dailyTotals(List.of())
                .build();
        BoardCardView module = BoardCardView.builder()
                .id(1L)
                .title("DBMS")
                .description("Notes and lab prep")
                .totalTasks(4)
                .completedTasks(1)
                .pendingTasks(3)
                .noteCount(2)
                .createdAt(LocalDateTime.now().minusDays(2))
                .build();
        CourseEnrollment enrollment = CourseEnrollment.builder()
                .id(50L)
                .userId(100L)
                .courseId(7L)
                .progressPercent(BigDecimal.valueOf(62.5))
                .lastActivityAt(LocalDateTime.now().minusDays(1))
                .build();
        Course course = Course.builder()
                .id(7L)
                .title("Algorithms")
                .shortDescription("Core algorithms course")
                .build();
        TimetableEntry timetableEntry = TimetableEntry.builder()
                .id(3L)
                .userId(100L)
                .title("Algorithms revision")
                .description("Two hour revision block")
                .entryType(TimetableEntryType.STUDY)
                .startAt(LocalDateTime.now().plusHours(2))
                .endAt(LocalDateTime.now().plusHours(4))
                .build();
        Reward reward = Reward.builder()
                .id(2L)
                .name("Coffee voucher")
                .pointsCost(100)
                .active(true)
                .build();
        Challenge challenge = Challenge.builder()
                .id(9L)
                .title("Focus Sprint")
                .challengeType(ChallengeType.FOCUSED_MINUTES)
                .targetValue(120)
                .pointsReward(40)
                .active(true)
                .startsAt(LocalDateTime.now().minusDays(1))
                .endsAt(LocalDateTime.now().plusDays(7))
                .build();
        FocusHistoryEntryView recentSession = FocusHistoryEntryView.builder()
                .sessionId(99L)
                .targetTitle("DBMS")
                .targetPath("/boards/1")
                .totalDurationMinutes(40)
                .focusDurationMinutes(35)
                .summaryText("Completed a strong manual session.")
                .build();

        when(userRepository.findByEmail("student@nimvara.app")).thenReturn(Optional.of(user));
        when(workspaceService.listBoardCardsForUser(100L)).thenReturn(List.of(module));
        when(focusSessionRepository.findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(100L)).thenReturn(Optional.of(activeSession));
        when(focusAnalyticsService.getSummary(100L)).thenReturn(focusSummary);
        when(focusAnalyticsService.getRecentHistory(100L, 3)).thenReturn(List.of(recentSession));
        when(focusTargetResolver.resolve(activeSession)).thenReturn(FocusTargetView.builder().title("DBMS").path("/boards/1").build());
        when(courseEnrollmentRepository.findByUserIdOrderByJoinedAtDesc(100L)).thenReturn(List.of(enrollment));
        when(courseRepository.findById(7L)).thenReturn(Optional.of(course));
        when(courseSectionRepository.findByCourseIdOrderBySortOrderAsc(7L)).thenReturn(List.of(
                CourseSection.builder().id(1L).courseId(7L).title("S1").build(),
                CourseSection.builder().id(2L).courseId(7L).title("S2").build()
        ));
        when(courseLessonRepository.findByCourseSectionIdOrderBySortOrderAsc(1L)).thenReturn(List.of(
                com.nimvara.courses.model.CourseLesson.builder().id(1L).courseSectionId(1L).title("L1").build(),
                com.nimvara.courses.model.CourseLesson.builder().id(2L).courseSectionId(1L).title("L2").build()
        ));
        when(courseLessonRepository.findByCourseSectionIdOrderBySortOrderAsc(2L)).thenReturn(List.of(
                com.nimvara.courses.model.CourseLesson.builder().id(3L).courseSectionId(2L).title("L3").build()
        ));
        when(courseLessonProgressRepository.countByCourseEnrollmentIdAndCompletedTrue(50L)).thenReturn(2L);
        when(courseAssignmentRepository.countByCourseId(7L)).thenReturn(2L);
        when(courseAssignmentSubmissionRepository.findByCourseEnrollmentIdOrderByUpdatedAtDesc(50L)).thenReturn(List.of(
                CourseAssignmentSubmission.builder().courseAssignmentId(1L).courseEnrollmentId(50L).status(CourseAssignmentSubmissionStatus.SUBMITTED).build()
        ));
        when(workspaceService.getTimetableForUser(100L)).thenReturn(List.of(timetableEntry));
        when(pointsService.getAvailablePoints(100L)).thenReturn(140);
        when(pointsService.getTotalEarnedPoints(100L)).thenReturn(220);
        when(rewardRepository.findByActiveTrueOrderByPointsCostAsc()).thenReturn(List.of(reward));
        when(rewardService.getRecentRedemptionViews(100L)).thenReturn(List.of(
                RewardRedemptionView.builder().rewardName("Coffee voucher").status(RedemptionStatus.SUCCESS).build()
        ));
        when(challengeRepository.findByActiveTrueAndStartsAtLessThanEqualAndEndsAtGreaterThanEqualOrderByCreatedAtDesc(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(challenge));
        when(challengeCompletionRepository.findByUserIdOrderByCompletedAtDesc(100L)).thenReturn(List.of());

        DashboardView dashboard = dashboardService.getDashboardData("student@nimvara.app");

        assertEquals("Student", dashboard.getStudentName());
        assertEquals(90, dashboard.getFocusSummary().getWeeklyFocusMinutes());
        assertEquals(1, dashboard.getModules().size());
        assertEquals(1, dashboard.getEnrolledCourses().size());
        assertEquals(1, dashboard.getUpcomingTimetable().size());
        assertEquals("Coffee voucher", dashboard.getRewardsAndChallenges().getFeaturedRewardName());
        assertEquals("DBMS", dashboard.getActiveSessionTargetTitle());
        assertEquals(4, dashboard.getQuickActions().size());
        assertEquals(1, dashboard.getRecentSessions().size());
    }

    @Test
    void testDashboardBuildsEmptyStateFriendlyActions() {
        UserEntity user = UserEntity.builder().id(101L).email("empty@nimvara.app").name("Empty").build();
        FocusAnalyticsSummaryView focusSummary = FocusAnalyticsSummaryView.builder()
                .totalFocusMinutes(0)
                .weeklyFocusMinutes(0)
                .averageSessionMinutes(0.0)
                .averageEngagementToday(0.0)
                .currentStreakDays(0L)
                .completedSessionCount(0)
                .dailyTotals(List.of())
                .build();

        when(userRepository.findByEmail("empty@nimvara.app")).thenReturn(Optional.of(user));
        when(workspaceService.listBoardCardsForUser(101L)).thenReturn(List.of());
        when(focusSessionRepository.findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(101L)).thenReturn(Optional.empty());
        when(focusAnalyticsService.getSummary(101L)).thenReturn(focusSummary);
        when(focusAnalyticsService.getRecentHistory(101L, 3)).thenReturn(List.of());
        when(courseEnrollmentRepository.findByUserIdOrderByJoinedAtDesc(101L)).thenReturn(List.of());
        when(workspaceService.getTimetableForUser(101L)).thenReturn(List.of());
        when(pointsService.getAvailablePoints(101L)).thenReturn(0);
        when(pointsService.getTotalEarnedPoints(101L)).thenReturn(0);
        when(rewardRepository.findByActiveTrueOrderByPointsCostAsc()).thenReturn(List.of());
        when(rewardService.getRecentRedemptionViews(101L)).thenReturn(List.of());
        when(challengeRepository.findByActiveTrueAndStartsAtLessThanEqualAndEndsAtGreaterThanEqualOrderByCreatedAtDesc(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());
        when(challengeCompletionRepository.findByUserIdOrderByCompletedAtDesc(101L)).thenReturn(List.of());

        DashboardView dashboard = dashboardService.getDashboardData("empty@nimvara.app");

        assertFalse(dashboard.getQuickActions().isEmpty());
        assertEquals("Create a module", dashboard.getQuickActions().get(1).getTitle());
        assertEquals("Browse courses", dashboard.getQuickActions().get(2).getTitle());
        assertEquals("Plan your timetable", dashboard.getQuickActions().get(3).getTitle());
        assertNotNull(dashboard.getRewardsAndChallenges());
    }
}
