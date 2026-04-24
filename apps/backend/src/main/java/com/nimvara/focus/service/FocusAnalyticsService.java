package com.nimvara.focus.service;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.focus.dto.FocusAnalyticsSummaryView;
import com.nimvara.focus.dto.FocusDailyTotalView;
import com.nimvara.focus.dto.FocusHistoryEntryView;
import com.nimvara.focus.dto.FocusReportView;
import com.nimvara.focus.dto.FocusScreenshotView;
import com.nimvara.focus.dto.FocusTargetView;
import com.nimvara.focus.dto.FocusTimelineEventView;
import com.nimvara.focus.model.EngagementState;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.SessionEvent;
import com.nimvara.focus.model.SessionEventType;
import com.nimvara.focus.model.SessionReport;
import com.nimvara.focus.model.SessionScreenshot;
import com.nimvara.focus.repository.FocusSessionRepository;
import com.nimvara.focus.repository.SessionEventRepository;
import com.nimvara.focus.repository.SessionReportRepository;
import com.nimvara.focus.repository.SessionScreenshotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FocusAnalyticsService {

    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("EEE");

    private final FocusSessionRepository focusSessionRepository;
    private final SessionReportRepository sessionReportRepository;
    private final SessionEventRepository sessionEventRepository;
    private final SessionScreenshotRepository sessionScreenshotRepository;
    private final FocusTargetResolver focusTargetResolver;

    public FocusAnalyticsSummaryView getSummary(Long userId) {
        List<FocusSession> sessions = focusSessionRepository.findByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(userId);
        Map<Long, SessionReport> reports = loadReports(sessions);

        int totalFocusSeconds = sessions.stream()
                .mapToInt(session -> effectiveFocusSeconds(session, reports.get(session.getId())))
                .sum();

        LocalDateTime weekStart = LocalDateTime.now().minusDays(7);
        int weeklyFocusSeconds = sessions.stream()
                .filter(session -> session.getEndedAt() != null && !session.getEndedAt().isBefore(weekStart))
                .mapToInt(session -> effectiveFocusSeconds(session, reports.get(session.getId())))
                .sum();

        double averageSessionMinutes = sessions.stream()
                .mapToInt(session -> secondsToMinutes(defaultDurationSeconds(session)))
                .average()
                .orElse(0.0);

        LocalDate today = LocalDate.now();
        double averageEngagementToday = sessions.stream()
                .filter(session -> session.getEndedAt() != null && today.equals(session.getEndedAt().toLocalDate()))
                .map(session -> averageEngagement(reports.get(session.getId()), session))
                .mapToDouble(BigDecimal::doubleValue)
                .average()
                .orElse(0.0);

        return FocusAnalyticsSummaryView.builder()
                .totalFocusMinutes(secondsToMinutes(totalFocusSeconds))
                .weeklyFocusMinutes(secondsToMinutes(weeklyFocusSeconds))
                .averageSessionMinutes(roundDouble(averageSessionMinutes))
                .averageEngagementToday(roundDouble(averageEngagementToday))
                .currentStreakDays(calculateCurrentStreak(sessions))
                .completedSessionCount(sessions.size())
                .dailyTotals(buildDailyTotals(sessions, reports))
                .build();
    }

    public long getCurrentStreakDays(Long userId) {
        return getSummary(userId).getCurrentStreakDays();
    }

    public double getAverageEngagementToday(Long userId) {
        return getSummary(userId).getAverageEngagementToday();
    }

    public List<FocusHistoryEntryView> getRecentHistory(Long userId, int limit) {
        List<FocusSession> sessions = focusSessionRepository.findTop10ByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(userId);
        Map<Long, SessionReport> reports = loadReports(sessions);
        return sessions.stream()
                .limit(limit)
                .map(session -> toHistoryEntry(session, reports.get(session.getId())))
                .toList();
    }

    public List<FocusHistoryEntryView> getHistory(Long userId) {
        List<FocusSession> sessions = focusSessionRepository.findByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(userId);
        Map<Long, SessionReport> reports = loadReports(sessions);
        return sessions.stream()
                .map(session -> toHistoryEntry(session, reports.get(session.getId())))
                .toList();
    }

    public FocusReportView getReportView(Long userId, Long sessionId) {
        FocusSession session = focusSessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
        if (!session.getUserId().equals(userId)) {
            throw new ResourceNotFoundException("Session not found");
        }

        SessionReport report = sessionReportRepository.findByFocusSessionId(sessionId).orElse(null);
        List<SessionEvent> events = sessionEventRepository.findByFocusSessionIdOrderByOccurredAtSecondAscIdAsc(sessionId);
        List<SessionScreenshot> screenshots = sessionScreenshotRepository.findByFocusSessionIdOrderByOccurredAtSecondAscIdAsc(sessionId);
        return toReportView(session, report, events, screenshots);
    }

    private List<FocusDailyTotalView> buildDailyTotals(List<FocusSession> sessions, Map<Long, SessionReport> reports) {
        LocalDate today = LocalDate.now();
        Map<LocalDate, Integer> totals = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            totals.put(date, 0);
        }

        for (FocusSession session : sessions) {
            if (session.getEndedAt() == null) {
                continue;
            }
            LocalDate date = session.getEndedAt().toLocalDate();
            if (!totals.containsKey(date)) {
                continue;
            }
            totals.computeIfPresent(date, (ignored, current) -> current + secondsToMinutes(effectiveFocusSeconds(session, reports.get(session.getId()))));
        }

        List<FocusDailyTotalView> dailyTotals = new ArrayList<>();
        totals.forEach((date, minutes) -> dailyTotals.add(FocusDailyTotalView.builder()
                .date(date)
                .label(date.format(DAY_LABEL))
                .totalMinutes(minutes)
                .build()));
        return dailyTotals;
    }

    private long calculateCurrentStreak(List<FocusSession> sessions) {
        Set<LocalDate> completedDates = sessions.stream()
                .map(FocusSession::getEndedAt)
                .filter(java.util.Objects::nonNull)
                .map(LocalDateTime::toLocalDate)
                .collect(Collectors.toSet());

        long streak = 0;
        LocalDate cursor = LocalDate.now();
        while (completedDates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private Map<Long, SessionReport> loadReports(List<FocusSession> sessions) {
        if (sessions.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> sessionIds = sessions.stream().map(FocusSession::getId).toList();
        return sessionReportRepository.findByFocusSessionIdIn(sessionIds).stream()
                .collect(Collectors.toMap(SessionReport::getFocusSessionId, report -> report));
    }

    private FocusHistoryEntryView toHistoryEntry(FocusSession session, SessionReport report) {
        FocusTargetView target = focusTargetResolver.resolve(session);
        return FocusHistoryEntryView.builder()
                .sessionId(session.getId())
                .contextType(session.getContextType())
                .status(session.getStatus())
                .targetTitle(target.getTitle())
                .targetPath(target.getPath())
                .startedAt(session.getStartedAt())
                .endedAt(session.getEndedAt())
                .totalDurationMinutes(secondsToMinutes(defaultDurationSeconds(session)))
                .focusDurationMinutes(secondsToMinutes(effectiveFocusSeconds(session, report)))
                .distractionDurationMinutes(secondsToMinutes(report != null ? safeInt(report.getDistractionTimeSeconds()) : 0))
                .fatigueDurationMinutes(secondsToMinutes(report != null ? safeInt(report.getFatigueTimeSeconds()) : 0))
                .averageEngagement(averageEngagement(report, session))
                .pointsAwarded(safeInt(session.getPointsAwarded()))
                .finalizationError(session.getFinalizationError())
                .summaryText(report != null && report.getSummaryText() != null && !report.getSummaryText().isBlank()
                        ? report.getSummaryText()
                        : fallbackSummary(session))
                .reportSource(report != null ? report.getReportSource().name() : session.getSource().name())
                .build();
    }

    private FocusReportView toReportView(FocusSession session,
                                         SessionReport report,
                                         List<SessionEvent> events,
                                         List<SessionScreenshot> screenshots) {
        FocusTargetView target = focusTargetResolver.resolve(session);
        return FocusReportView.builder()
                .sessionId(session.getId())
                .contextType(session.getContextType())
                .status(session.getStatus())
                .targetTitle(target.getTitle())
                .targetSubtitle(target.getSubtitle())
                .targetPath(target.getPath())
                .startedAt(session.getStartedAt())
                .endedAt(session.getEndedAt())
                .totalDurationMinutes(secondsToMinutes(defaultDurationSeconds(session)))
                .focusDurationMinutes(secondsToMinutes(effectiveFocusSeconds(session, report)))
                .distractionDurationMinutes(secondsToMinutes(report != null ? safeInt(report.getDistractionTimeSeconds()) : 0))
                .fatigueDurationMinutes(secondsToMinutes(report != null ? safeInt(report.getFatigueTimeSeconds()) : 0))
                .awayDurationMinutes(secondsToMinutes(report != null ? safeInt(report.getAwayTimeSeconds()) : 0))
                .focusPercentage(report != null ? report.getFocusPercentage() : BigDecimal.ZERO)
                .distractionPercentage(report != null ? report.getDistractionPercentage() : BigDecimal.ZERO)
                .fatiguePercentage(report != null ? report.getFatiguePercentage() : BigDecimal.ZERO)
                .awayPercentage(report != null ? report.getAwayPercentage() : BigDecimal.ZERO)
                .averageEngagement(averageEngagement(report, session))
                .peakEngagement(report != null ? safeInt(report.getPeakEngagement()) : session.getEngagementState().getScore())
                .minEngagement(report != null ? safeInt(report.getMinEngagement()) : session.getEngagementState().getScore())
                .stateTransitions(report != null ? safeInt(report.getStateTransitions()) : 0)
                .pointsAwarded(safeInt(session.getPointsAwarded()))
                .finalizationError(session.getFinalizationError())
                .reportSource(report != null ? report.getReportSource().name() : session.getSource().name())
                .summaryText(report != null && report.getSummaryText() != null && !report.getSummaryText().isBlank()
                        ? report.getSummaryText()
                        : fallbackSummary(session))
                .timeline(events.stream().map(this::toTimelineEvent).toList())
                .screenshots(screenshots.stream().map(screenshot -> FocusScreenshotView.builder()
                        .screenshotId(screenshot.getId())
                        .timeLabel(screenshot.getTimeLabel())
                        .reason(screenshot.getReason())
                        .imageUrl("/focus/" + session.getId() + "/screenshots/" + screenshot.getId())
                        .build()).toList())
                .build();
    }

    private FocusTimelineEventView toTimelineEvent(SessionEvent event) {
        return FocusTimelineEventView.builder()
                .screenshotId(event.getScreenshotId())
                .eventType(event.getEventType())
                .title(eventTitle(event))
                .description(eventDescription(event))
                .timeLabel(event.getTimeLabel() != null ? event.getTimeLabel() : formatTimeLabel(event.getOccurredAtSecond()))
                .occurredAtSecond(event.getOccurredAtSecond())
                .engagementScore(event.getEngagementScore())
                .engagementState(event.getEngagementState())
                .build();
    }

    private String eventTitle(SessionEvent event) {
        return switch (event.getEventType()) {
            case SESSION_STARTED -> "Session started";
            case SESSION_STOPPED -> "Session stopped";
            case SESSION_COMPLETED -> "Report finalized";
            case MANUAL_FOCUS_MARK -> "Marked focused";
            case MANUAL_BREAK_MARK -> "Marked break state";
            case NOTE_ADDED -> "Note added";
            case DEDUCTION -> "Deduction recorded";
            case STATE_TRANSITION -> "State transition";
            case SCREENSHOT -> "Screenshot captured";
            case AI_IMPORT_COMPLETED -> "AI import completed";
            case USER_NOTE -> "User note";
        };
    }

    private String eventDescription(SessionEvent event) {
        if (event.getReason() != null && !event.getReason().isBlank()) {
            return event.getReason();
        }
        if (event.getEngagementState() != null) {
            return "State: " + event.getEngagementState().name();
        }
        return "Backend-generated timeline event";
    }

    private BigDecimal averageEngagement(SessionReport report, FocusSession session) {
        if (report != null && report.getAverageEngagement() != null) {
            return report.getAverageEngagement();
        }
        return BigDecimal.valueOf(session.getEngagementState().getScore());
    }

    private int effectiveFocusSeconds(FocusSession session, SessionReport report) {
        if (report != null && report.getFocusTimeSeconds() != null) {
            return report.getFocusTimeSeconds();
        }
        return defaultDurationSeconds(session);
    }

    private int defaultDurationSeconds(FocusSession session) {
        return Math.max(0, safeInt(session.getDurationSeconds()));
    }

    private int secondsToMinutes(int seconds) {
        return Math.max(0, seconds / 60);
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private double roundDouble(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private String fallbackSummary(FocusSession session) {
        if (session.getStatus().name().startsWith("STOP_")) {
            return "Session ended, but the AI analytics import is still pending.";
        }
        return "Manual focus session completed in the backend without AI enrichment.";
    }

    private String formatTimeLabel(Integer occurredAtSecond) {
        int seconds = Math.max(0, safeInt(occurredAtSecond));
        int minutes = seconds / 60;
        int remainingSeconds = seconds % 60;
        return String.format("%02d:%02d", minutes, remainingSeconds);
    }
}
