package com.nimvara.dashboard.service;

import com.nimvara.challenges.model.Challenge;
import com.nimvara.challenges.repository.ChallengeCompletionRepository;
import com.nimvara.challenges.repository.ChallengeRepository;
import com.nimvara.courses.model.Course;
import com.nimvara.courses.model.CourseAssignmentSubmissionStatus;
import com.nimvara.courses.model.CourseEnrollment;
import com.nimvara.courses.repository.CourseAssignmentRepository;
import com.nimvara.courses.repository.CourseAssignmentSubmissionRepository;
import com.nimvara.courses.repository.CourseEnrollmentRepository;
import com.nimvara.courses.repository.CourseLessonProgressRepository;
import com.nimvara.courses.repository.CourseLessonRepository;
import com.nimvara.courses.repository.CourseRepository;
import com.nimvara.courses.repository.CourseSectionRepository;
import com.nimvara.dashboard.dto.DashboardView;
import com.nimvara.dashboard.dto.DashboardCourseSummaryView;
import com.nimvara.dashboard.dto.DashboardQuickActionView;
import com.nimvara.dashboard.dto.DashboardRewardChallengeSummaryView;
import com.nimvara.dashboard.dto.DashboardTimetableItemView;
import com.nimvara.focus.dto.FocusAnalyticsSummaryView;
import com.nimvara.focus.dto.FocusHistoryEntryView;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.repository.FocusSessionRepository;
import com.nimvara.focus.service.FocusAnalyticsService;
import com.nimvara.focus.service.FocusTargetResolver;
import com.nimvara.reward.model.Reward;
import com.nimvara.reward.dto.RewardRedemptionView;
import com.nimvara.reward.repository.RewardRepository;
import com.nimvara.reward.service.PointsService;
import com.nimvara.reward.service.RewardService;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import com.nimvara.workspace.dto.BoardCardView;
import com.nimvara.workspace.model.TimetableEntry;
import com.nimvara.workspace.service.WorkspaceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

    private final UserRepository userRepository;
    private final FocusSessionRepository focusSessionRepository;
    private final PointsService pointsService;
    private final WorkspaceService workspaceService;
    private final FocusAnalyticsService focusAnalyticsService;
    private final FocusTargetResolver focusTargetResolver;
    private final CourseEnrollmentRepository courseEnrollmentRepository;
    private final CourseRepository courseRepository;
    private final CourseSectionRepository courseSectionRepository;
    private final CourseLessonRepository courseLessonRepository;
    private final CourseLessonProgressRepository courseLessonProgressRepository;
    private final CourseAssignmentRepository courseAssignmentRepository;
    private final CourseAssignmentSubmissionRepository courseAssignmentSubmissionRepository;
    private final RewardRepository rewardRepository;
    private final RewardService rewardService;
    private final ChallengeRepository challengeRepository;
    private final ChallengeCompletionRepository challengeCompletionRepository;

    public DashboardView getDashboardData(String email) {
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        List<BoardCardView> modules = workspaceService.listBoardCardsForUser(user.getId()).stream()
                .sorted(Comparator.comparingInt(BoardCardView::getPendingTasks).reversed()
                        .thenComparing(BoardCardView::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(3)
                .toList();
        Optional<FocusSession> activeSession = focusSessionRepository
                .findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(user.getId());
        FocusAnalyticsSummaryView analytics = focusAnalyticsService.getSummary(user.getId());
        List<FocusHistoryEntryView> recentSessions = focusAnalyticsService.getRecentHistory(user.getId(), 3);
        List<DashboardCourseSummaryView> enrolledCourses = buildCourseSummaries(user.getId());
        List<DashboardTimetableItemView> upcomingTimetable = buildUpcomingTimetable(user.getId());
        DashboardRewardChallengeSummaryView rewardsAndChallenges = buildRewardChallengeSummary(user.getId());
        List<DashboardQuickActionView> quickActions = buildQuickActions(
                activeSession.orElse(null),
                modules,
                enrolledCourses,
                upcomingTimetable,
                rewardsAndChallenges
        );

        return DashboardView.builder()
                .studentName(user.getName())
                .focusSummary(analytics)
                .activeSession(activeSession.orElse(null))
                .activeSessionTargetTitle(activeSession.map(session -> focusTargetResolver.resolve(session).getTitle()).orElse(null))
                .activeSessionTargetPath(activeSession.map(session -> focusTargetResolver.resolve(session).getPath()).orElse("/focus"))
                .modules(modules)
                .enrolledCourses(enrolledCourses)
                .upcomingTimetable(upcomingTimetable)
                .rewardsAndChallenges(rewardsAndChallenges)
                .quickActions(quickActions)
                .recentSessions(recentSessions)
                .build();
    }

    private List<DashboardCourseSummaryView> buildCourseSummaries(Long userId) {
        return courseEnrollmentRepository.findByUserIdOrderByJoinedAtDesc(userId).stream()
                .map(this::toCourseSummary)
                .filter(Objects::nonNull)
                .limit(3)
                .toList();
    }

    private DashboardCourseSummaryView toCourseSummary(CourseEnrollment enrollment) {
        Course course = courseRepository.findById(enrollment.getCourseId()).orElse(null);
        if (course == null) {
            return null;
        }

        int totalLessons = countLessons(course.getId());
        int completedLessons = (int) courseLessonProgressRepository.countByCourseEnrollmentIdAndCompletedTrue(enrollment.getId());
        int assignmentCount = (int) courseAssignmentRepository.countByCourseId(course.getId());
        int submittedAssignmentCount = (int) courseAssignmentSubmissionRepository
                .findByCourseEnrollmentIdOrderByUpdatedAtDesc(enrollment.getId())
                .stream()
                .filter(submission -> submission.getStatus() == CourseAssignmentSubmissionStatus.SUBMITTED
                        || submission.getStatus() == CourseAssignmentSubmissionStatus.REVIEWED)
                .count();

        return DashboardCourseSummaryView.builder()
                .courseId(course.getId())
                .title(course.getTitle())
                .shortDescription(course.getShortDescription())
                .progressPercent(enrollment.getProgressPercent() != null ? enrollment.getProgressPercent().doubleValue() : 0.0)
                .totalLessons(totalLessons)
                .completedLessons(completedLessons)
                .assignmentCount(assignmentCount)
                .submittedAssignmentCount(submittedAssignmentCount)
                .lastActivityAt(enrollment.getLastActivityAt())
                .path("/courses/" + course.getId())
                .build();
    }

    private int countLessons(Long courseId) {
        return courseSectionRepository.findByCourseIdOrderBySortOrderAsc(courseId).stream()
                .mapToInt(section -> courseLessonRepository.findByCourseSectionIdOrderBySortOrderAsc(section.getId()).size())
                .sum();
    }

    private List<DashboardTimetableItemView> buildUpcomingTimetable(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        return workspaceService.getTimetableForUser(userId).stream()
                .filter(entry -> entry.getEndAt() != null && entry.getEndAt().isAfter(now))
                .sorted(Comparator.comparing(TimetableEntry::getStartAt))
                .limit(4)
                .map(entry -> DashboardTimetableItemView.builder()
                        .id(entry.getId())
                        .title(entry.getTitle())
                        .description(entry.getDescription())
                        .entryType(entry.getEntryType())
                        .startAt(entry.getStartAt())
                        .endAt(entry.getEndAt())
                        .path("/timetable")
                        .build())
                .toList();
    }

    private DashboardRewardChallengeSummaryView buildRewardChallengeSummary(Long userId) {
        int availablePoints = pointsService.getAvailablePoints(userId);
        int totalPointsEarned = pointsService.getTotalEarnedPoints(userId);

        List<Reward> rewards = rewardRepository.findByActiveTrueOrderByPointsCostAsc();
        long redeemableRewardsCount = rewards.stream()
                .filter(reward -> reward.getPointsCost() <= availablePoints)
                .count();
        Reward featuredReward = rewards.stream()
                .filter(reward -> reward.getPointsCost() <= availablePoints)
                .findFirst()
                .orElse(rewards.isEmpty() ? null : rewards.get(0));

        LocalDateTime now = LocalDateTime.now();
        List<Challenge> activeChallenges = challengeRepository
                .findByActiveTrueAndStartsAtLessThanEqualAndEndsAtGreaterThanEqualOrderByCreatedAtDesc(now, now);
        Set<Long> completedChallengeIds = challengeCompletionRepository.findByUserIdOrderByCompletedAtDesc(userId).stream()
                .map(completion -> completion.getChallengeId())
                .collect(Collectors.toSet());
        Challenge featuredChallenge = activeChallenges.isEmpty() ? null : activeChallenges.get(0);
        List<RewardRedemptionView> recentRedemptions = rewardService.getRecentRedemptionViews(userId);

        return DashboardRewardChallengeSummaryView.builder()
                .pointsBalance(availablePoints)
                .totalPointsEarned(totalPointsEarned)
                .redeemableRewardsCount((int) redeemableRewardsCount)
                .featuredRewardName(featuredReward != null ? featuredReward.getName() : null)
                .featuredRewardCost(featuredReward != null ? featuredReward.getPointsCost() : null)
                .featuredRewardAffordable(featuredReward != null && featuredReward.getPointsCost() <= availablePoints)
                .activeChallengesCount(activeChallenges.size())
                .completedChallengesCount(completedChallengeIds.size())
                .featuredChallengeTitle(featuredChallenge != null ? featuredChallenge.getTitle() : null)
                .featuredChallengeRewardPoints(featuredChallenge != null ? featuredChallenge.getPointsReward() : null)
                .featuredChallengeCompleted(featuredChallenge != null && completedChallengeIds.contains(featuredChallenge.getId()))
                .recentRedemptions(recentRedemptions)
                .build();
    }

    private List<DashboardQuickActionView> buildQuickActions(FocusSession activeSession,
                                                             List<BoardCardView> modules,
                                                             List<DashboardCourseSummaryView> enrolledCourses,
                                                             List<DashboardTimetableItemView> upcomingTimetable,
                                                             DashboardRewardChallengeSummaryView rewardsAndChallenges) {
        List<DashboardQuickActionView> actions = new ArrayList<>();

        if (activeSession != null) {
            actions.add(DashboardQuickActionView.builder()
                    .title("Resume focus session")
                    .description("Return to the active session and keep the timer running.")
                    .path("/focus/active")
                    .style("primary")
                    .build());
        } else {
            actions.add(DashboardQuickActionView.builder()
                    .title("Start a focus session")
                    .description("Launch a new focused study block from the Focus Hub.")
                    .path("/focus")
                    .style("primary")
                    .build());
        }

        BoardCardView moduleActionTarget = modules.stream()
                .max(Comparator.comparingInt(BoardCardView::getPendingTasks))
                .orElse(null);
        if (moduleActionTarget != null) {
            actions.add(DashboardQuickActionView.builder()
                    .title("Open next module")
                    .description("Continue " + moduleActionTarget.getTitle() + " and clear pending tasks.")
                    .path("/boards/" + moduleActionTarget.getId())
                    .style("secondary")
                    .build());
        } else {
            actions.add(DashboardQuickActionView.builder()
                    .title("Create a module")
                    .description("Set up your first study module for notes, tasks, and focus tracking.")
                    .path("/boards/new")
                    .style("secondary")
                    .build());
        }

        DashboardCourseSummaryView courseActionTarget = enrolledCourses.stream()
                .min(Comparator.comparing(DashboardCourseSummaryView::getProgressPercent))
                .orElse(null);
        if (courseActionTarget != null) {
            actions.add(DashboardQuickActionView.builder()
                    .title("Continue a course")
                    .description("Pick up " + courseActionTarget.getTitle() + " and move your progress forward.")
                    .path(courseActionTarget.getPath())
                    .style("ghost")
                    .build());
        } else {
            actions.add(DashboardQuickActionView.builder()
                    .title("Browse courses")
                    .description("Enroll in a course to bring lessons and assignments into your dashboard.")
                    .path("/courses")
                    .style("ghost")
                    .build());
        }

        if (!upcomingTimetable.isEmpty()) {
            actions.add(DashboardQuickActionView.builder()
                    .title("Check the timetable")
                    .description("Your next scheduled item is " + upcomingTimetable.get(0).getTitle() + ".")
                    .path("/timetable")
                    .style("ghost")
                    .build());
        } else if (rewardsAndChallenges.getFeaturedRewardName() != null) {
            actions.add(DashboardQuickActionView.builder()
                    .title("Open rewards")
                    .description("Review rewards and active challenges from the rewards area.")
                    .path("/rewards")
                    .style("ghost")
                    .build());
        } else {
            actions.add(DashboardQuickActionView.builder()
                    .title("Plan your timetable")
                    .description("Add your next study slot so the dashboard can surface upcoming work.")
                    .path("/timetable/new")
                    .style("ghost")
                    .build());
        }

        return actions;
    }
}
