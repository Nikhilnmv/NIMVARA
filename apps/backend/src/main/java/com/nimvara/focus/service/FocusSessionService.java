package com.nimvara.focus.service;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.courses.model.CourseEnrollment;
import com.nimvara.courses.repository.CourseEnrollmentRepository;
import com.nimvara.focus.ai.FocusAiClient;
import com.nimvara.focus.ai.FocusAiClientException;
import com.nimvara.focus.ai.dto.FocusAiHealthResponse;
import com.nimvara.focus.ai.dto.FocusAiSummaryResponse;
import com.nimvara.focus.ai.dto.FocusAiTimelineResponse;
import com.nimvara.focus.dto.FocusLiveSessionView;
import com.nimvara.focus.dto.FocusTargetView;
import com.nimvara.focus.event.FocusSessionCompletedEvent;
import com.nimvara.focus.model.EngagementState;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusMonitorMode;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.FocusSessionSource;
import com.nimvara.focus.model.FocusSessionStatus;
import com.nimvara.focus.model.SessionEvent;
import com.nimvara.focus.model.SessionEventType;
import com.nimvara.focus.model.SessionReport;
import com.nimvara.focus.model.SessionScreenshot;
import com.nimvara.focus.repository.FocusSessionRepository;
import com.nimvara.focus.repository.SessionEventRepository;
import com.nimvara.focus.repository.SessionReportRepository;
import com.nimvara.focus.repository.SessionScreenshotRepository;
import com.nimvara.points.model.PointsEntryType;
import com.nimvara.points.model.PointsSourceType;
import com.nimvara.points.service.PointsLedgerService;
import com.nimvara.focus.service.PointsPolicy;
import com.nimvara.workspace.model.WorkspaceModule;
import com.nimvara.workspace.repository.WorkspaceModuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class FocusSessionService {

    private final FocusSessionRepository focusSessionRepository;
    private final SessionReportRepository sessionReportRepository;
    private final SessionEventRepository sessionEventRepository;
    private final SessionScreenshotRepository sessionScreenshotRepository;
    private final WorkspaceModuleRepository workspaceModuleRepository;
    private final CourseEnrollmentRepository courseEnrollmentRepository;
    private final PointsPolicy pointsPolicy;
    private final PointsLedgerService pointsLedgerService;
    private final FocusTargetResolver focusTargetResolver;
    private final FocusAiClient focusAiClient;
    private final FocusAiImportService focusAiImportService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public FocusSession startSession(Long userId, FocusContextType contextType, Long targetId, FocusMonitorMode monitorMode) {
        FocusContextType effectiveContextType = contextType == null ? FocusContextType.STANDALONE : contextType;
        FocusMonitorMode effectiveMonitorMode = monitorMode == null ? FocusMonitorMode.WINDOWED_SMALL : monitorMode;
        ValidatedTarget target = validateTargetOwnership(userId, effectiveContextType, targetId);
        Optional<FocusSession> existingSession = focusSessionRepository.findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(userId);
        if (existingSession.isPresent()) {
            log.info("User {} attempted to start a second focus session while session {} is unresolved", userId, existingSession.get().getId());
            throw new IllegalStateException("A focus session is already active. Finish it before starting a new one.");
        }

        if (!focusAiClient.isEnabled()) {
            return startManualSession(userId, effectiveContextType, target);
        }

        FocusAiHealthResponse health = focusAiClient.getHealth();
        if (!health.ready()) {
            throw new FocusAiClientException(health.message());
        }

        FocusSession session = FocusSession.builder()
                .userId(userId)
                .contextType(effectiveContextType)
                .workspaceModuleId(target.workspaceModuleId())
                .courseEnrollmentId(target.courseEnrollmentId())
                .startedAt(LocalDateTime.now())
                .source(FocusSessionSource.AI_IMPORTED)
                .status(FocusSessionStatus.ACTIVE)
                .lastEngagementState(EngagementState.NORMAL)
                .pointsAwarded(0)
                .build();

        FocusSession saved = focusSessionRepository.save(session);
        try {
            var aiStart = focusAiClient.startSession(userId, effectiveContextType, target.externalTargetId(), target.targetLabel(), effectiveMonitorMode);
            try {
                saved.setAiSessionId(aiStart.sessionId());
                saved.setFinalizationError(null);
                saved = focusSessionRepository.save(saved);
                recordEvent(saved, SessionEventType.SESSION_STARTED, 0, "AI-backed session started", EngagementState.NORMAL);
                log.info("Started AI-backed focus session {} (AI session {}) for user {}", saved.getId(), aiStart.sessionId(), userId);
                return saved;
            } catch (RuntimeException persistenceException) {
                try {
                    focusAiClient.stopSession(aiStart.sessionId());
                } catch (RuntimeException cleanupException) {
                    log.error("Failed to clean up AI session {} after backend persistence error", aiStart.sessionId(), cleanupException);
                }
                throw persistenceException;
            }
        } catch (RuntimeException exception) {
            log.error("Failed to start AI session for backend focus session {}", saved.getId(), exception);
            throw exception;
        }
    }

    @Transactional
    public FocusSession endSession(Long userId, Long sessionId) {
        FocusSession session = getSessionForUser(userId, sessionId);

        if (!focusAiClient.isEnabled()) {
            return endManualSession(session);
        }

        if (session.getStatus() != FocusSessionStatus.ACTIVE && session.getStatus() != FocusSessionStatus.STOP_FAILED) {
            throw new IllegalStateException("Session is already ended");
        }
        if (session.getAiSessionId() == null || session.getAiSessionId().isBlank()) {
            throw new IllegalStateException("AI session is missing for this focus session");
        }

        FocusAiSummaryResponse stopSummary;
        try {
            stopSummary = focusAiClient.stopSession(session.getAiSessionId());
        } catch (RuntimeException stopException) {
            try {
                stopSummary = focusAiClient.getReport(session.getAiSessionId());
                log.warn("AI stop call failed for session {}, but report retrieval succeeded. Proceeding with import.", session.getId());
            } catch (RuntimeException reportException) {
                markStopFailed(session, stopException);
                throw new IllegalStateException("AI stop failed. Retry ending the session.", stopException);
            }
        }

        return finalizeIntegratedSession(session, stopSummary, true);
    }

    @Transactional
    public FocusSession retryImport(Long userId, Long sessionId) {
        FocusSession session = getSessionForUser(userId, sessionId);
        if (!focusAiClient.isEnabled()) {
            throw new IllegalStateException("AI integration is disabled");
        }
        if (session.getAiSessionId() == null || session.getAiSessionId().isBlank()) {
            throw new IllegalStateException("AI session is missing for this focus session");
        }

        FocusAiSummaryResponse summary = focusAiClient.getReport(session.getAiSessionId());
        return finalizeIntegratedSession(session, summary, session.getStatus() != FocusSessionStatus.COMPLETED);
    }

    @Transactional
    public FocusSession setEngagement(Long userId, Long sessionId, EngagementState state) {
        FocusSession session = getSessionForUser(userId, sessionId);

        if (session.getStatus() != FocusSessionStatus.ACTIVE) {
            throw new IllegalStateException("Cannot update engagement for ended session");
        }

        if (session.getEngagementState() == state) {
            return session;
        }

        session.setEngagementState(state);
        FocusSession saved = focusSessionRepository.save(session);
        recordEvent(
                saved,
                state == EngagementState.FOCUSED ? SessionEventType.MANUAL_FOCUS_MARK : SessionEventType.MANUAL_BREAK_MARK,
                calculateDurationSeconds(saved.getStartedAt(), LocalDateTime.now()),
                "Student updated engagement to " + state.name(),
                state
        );
        return saved;
    }

    public Optional<FocusSession> getActiveSession(Long userId) {
        return focusSessionRepository.findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(userId);
    }

    public List<FocusSession> getRecentSessions(Long userId) {
        return focusSessionRepository.findTop10ByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(userId);
    }

    public FocusSession getSessionForUser(Long userId, Long sessionId) {
        FocusSession session = focusSessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found"));

        if (!session.getUserId().equals(userId)) {
            throw new ResourceNotFoundException("Session not found");
        }

        return session;
    }

    public SessionReport getReportForSession(Long userId, Long sessionId) {
        getSessionForUser(userId, sessionId);
        return sessionReportRepository.findByFocusSessionId(sessionId).orElse(null);
    }

    public List<SessionEvent> getEventsForSession(Long userId, Long sessionId) {
        getSessionForUser(userId, sessionId);
        return sessionEventRepository.findByFocusSessionIdOrderByOccurredAtSecondAscIdAsc(sessionId);
    }

    public List<SessionScreenshot> getScreenshotsForSession(Long userId, Long sessionId) {
        getSessionForUser(userId, sessionId);
        return sessionScreenshotRepository.findByFocusSessionIdOrderByOccurredAtSecondAscIdAsc(sessionId);
    }

    public SessionScreenshot getScreenshotForSession(Long userId, Long sessionId, Long screenshotId) {
        getSessionForUser(userId, sessionId);
        return sessionScreenshotRepository.findByIdAndFocusSessionId(screenshotId, sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Screenshot not found"));
    }

    public FocusLiveSessionView getLiveSessionView(Long userId, Long sessionId) {
        FocusSession session = getSessionForUser(userId, sessionId);
        FocusTargetView target = focusTargetResolver.resolve(session);

        if (!focusAiClient.isEnabled() || session.getAiSessionId() == null || session.getAiSessionId().isBlank()) {
            return FocusLiveSessionView.builder()
                    .sessionId(session.getId())
                    .status(session.getStatus())
                    .aiConnected(false)
                    .targetTitle(target.getTitle())
                    .currentState(session.getEngagementState())
                    .currentScore(session.getEngagementState().getScore())
                    .trackedFocusMinutes(Math.max(0, calculateDurationSeconds(session.getStartedAt(), LocalDateTime.now()) / 60))
                    .averageEngagement((double) session.getEngagementState().getScore())
                    .message("AI integration is disabled; manual fallback mode is active.")
                    .monitorMode(FocusMonitorMode.HIDDEN)
                    .monitorVisible(false)
                    .build();
        }

        try {
            FocusAiSummaryResponse summary = focusAiClient.getReport(session.getAiSessionId());
            var monitorStatus = focusAiClient.getMonitorStatus(session.getAiSessionId());
            EngagementState liveState = focusAiImportService.mapState(lastValue(summary.engagementStates()));
            Integer liveScore = summary.engagementScores() != null && !summary.engagementScores().isEmpty()
                    ? (int) Math.round(summary.engagementScores().get(summary.engagementScores().size() - 1))
                    : liveState.getScore();
            return FocusLiveSessionView.builder()
                    .sessionId(session.getId())
                    .status(session.getStatus())
                    .aiConnected(true)
                    .targetTitle(target.getTitle())
                    .currentState(liveState)
                    .currentScore(liveScore)
                    .trackedFocusMinutes(Math.max(0, (int) Math.round(summary.focusTime() / 60.0)))
                    .averageEngagement(summary.averageEngagement())
                    .message("AI tracking is active for this session.")
                    .monitorMode(FocusMonitorMode.fromAi(monitorStatus.mode(), monitorStatus.windowMode()))
                    .monitorVisible(monitorStatus.windowVisible())
                    .build();
        } catch (RuntimeException exception) {
            log.warn("Live AI snapshot failed for focus session {}", session.getId(), exception);
            return FocusLiveSessionView.builder()
                    .sessionId(session.getId())
                    .status(session.getStatus())
                    .aiConnected(false)
                    .targetTitle(target.getTitle())
                    .currentState(session.getEngagementState())
                    .currentScore(session.getEngagementState().getScore())
                    .trackedFocusMinutes(Math.max(0, calculateDurationSeconds(session.getStartedAt(), LocalDateTime.now()) / 60))
                    .averageEngagement((double) session.getEngagementState().getScore())
                    .message("AI tracker is temporarily unavailable. Retry in a few seconds.")
                    .monitorMode(FocusMonitorMode.HIDDEN)
                    .monitorVisible(false)
                    .build();
        }
    }

    public FocusMonitorMode updateMonitorMode(Long userId, Long sessionId, FocusMonitorMode monitorMode) {
        FocusSession session = getSessionForUser(userId, sessionId);
        if (session.getStatus() != FocusSessionStatus.ACTIVE) {
            throw new IllegalStateException("Monitor controls are only available for an active session");
        }
        if (!focusAiClient.isEnabled() || session.getAiSessionId() == null || session.getAiSessionId().isBlank()) {
            throw new IllegalStateException("AI monitor controls are unavailable for this session");
        }
        var monitorStatus = focusAiClient.updateMonitorMode(session.getAiSessionId(), monitorMode);
        return FocusMonitorMode.fromAi(monitorStatus.mode(), monitorStatus.windowMode());
    }

    private FocusSession finalizeIntegratedSession(FocusSession session,
                                                   FocusAiSummaryResponse summary,
                                                   boolean publishCompletionEvent) {
        try {
            FocusAiTimelineResponse timeline = focusAiClient.getTimeline(session.getAiSessionId());
            FocusAiImportService.ImportedFocusSessionData imported = focusAiImportService.importSessionAnalytics(session, summary, timeline);

            session.setStartedAt(imported.startedAt());
            session.setEndedAt(imported.endedAt());
            session.setDurationSeconds(imported.durationSeconds());
            session.setEngagementState(imported.lastState());
            session.setStatus(FocusSessionStatus.COMPLETED);
            session.setSource(FocusSessionSource.AI_IMPORTED);
            session.setFinalizationError(null);

            int durationMinutes = Math.max(0, imported.durationSeconds() / 60);
            int points = pointsPolicy.computePoints(durationMinutes, imported.lastState());
            session.setPointsAwarded(points);
            FocusSession saved = focusSessionRepository.save(session);

            awardLegacyPointsIfEligible(saved.getUserId(), saved, durationMinutes, points);
            if (publishCompletionEvent) {
                eventPublisher.publishEvent(new FocusSessionCompletedEvent(this, saved.getId(), saved.getUserId()));
            }
            return saved;
        } catch (RuntimeException exception) {
            markPendingImport(session, summary, exception);
            throw new IllegalStateException("AI session stopped, but analytics import is pending. Retry import from the report page.", exception);
        }
    }

    private FocusSession startManualSession(Long userId, FocusContextType contextType, ValidatedTarget target) {
        FocusSession session = FocusSession.builder()
                .userId(userId)
                .contextType(contextType)
                .workspaceModuleId(target.workspaceModuleId())
                .courseEnrollmentId(target.courseEnrollmentId())
                .startedAt(LocalDateTime.now())
                .source(FocusSessionSource.MANUAL)
                .status(FocusSessionStatus.ACTIVE)
                .lastEngagementState(EngagementState.FOCUSED)
                .pointsAwarded(0)
                .build();

        FocusSession saved = focusSessionRepository.save(session);
        recordEvent(saved, SessionEventType.SESSION_STARTED, 0, "Manual fallback session started", saved.getEngagementState());
        return saved;
    }

    private FocusSession endManualSession(FocusSession session) {
        if (session.getStatus() != FocusSessionStatus.ACTIVE) {
            throw new IllegalStateException("Session is already ended");
        }

        LocalDateTime now = LocalDateTime.now();
        session.setEndedAt(now);
        session.setStatus(FocusSessionStatus.COMPLETED);

        int durationSeconds = calculateDurationSeconds(session.getStartedAt(), now);
        int durationMinutes = Math.max(0, durationSeconds / 60);
        session.setDurationSeconds(durationSeconds);

        FocusSession saved = focusSessionRepository.save(session);
        recordEvent(saved, SessionEventType.SESSION_STOPPED, durationSeconds, "Manual session ended", saved.getEngagementState());

        int points = pointsPolicy.computePoints(durationMinutes, session.getEngagementState());
        saved.setPointsAwarded(points);
        saved = focusSessionRepository.save(saved);

        awardLegacyPointsIfEligible(saved.getUserId(), saved, durationMinutes, points);
        upsertManualReport(saved);
        recordEvent(saved, SessionEventType.SESSION_COMPLETED, durationSeconds, "Manual backend report generated", saved.getEngagementState());
        eventPublisher.publishEvent(new FocusSessionCompletedEvent(this, saved.getId(), saved.getUserId()));
        return saved;
    }

    private ValidatedTarget validateTargetOwnership(Long userId, FocusContextType contextType, Long targetId) {
        if (contextType == FocusContextType.STANDALONE) {
            return new ValidatedTarget(targetId, null, null, "Independent Focus Session");
        }
        if (contextType == FocusContextType.WORKSPACE) {
            if (targetId == null) {
                throw new IllegalArgumentException("Workspace target ID cannot be null");
            }
            WorkspaceModule module = workspaceModuleRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Workspace Module not found"));
            if (!module.getUserId().equals(userId)) {
                throw new ResourceNotFoundException("Workspace Module not found");
            }
            return new ValidatedTarget(module.getId(), module.getId(), null, module.getTitle());
        }
        if (contextType == FocusContextType.COURSE) {
            if (targetId == null) {
                throw new IllegalArgumentException("Course target ID cannot be null");
            }
            CourseEnrollment enrollment = courseEnrollmentRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Course Enrollment not found"));
            if (!enrollment.getUserId().equals(userId)) {
                throw new ResourceNotFoundException("Course Enrollment not found");
            }
            FocusSession session = FocusSession.builder()
                    .contextType(FocusContextType.COURSE)
                    .courseEnrollmentId(enrollment.getId())
                    .build();
            return new ValidatedTarget(enrollment.getId(), null, enrollment.getId(), focusTargetResolver.resolve(session).getTitle());
        }
        throw new IllegalArgumentException("Unsupported FocusContextType: " + contextType);
    }

    private void markStopFailed(FocusSession session, RuntimeException exception) {
        session.setStatus(FocusSessionStatus.STOP_FAILED);
        session.setFinalizationError(trimMessage(exception));
        focusSessionRepository.save(session);
    }

    private void markPendingImport(FocusSession session, FocusAiSummaryResponse summary, RuntimeException exception) {
        session.setStartedAt(parseDateTime(summary.startTime(), session.getStartedAt()));
        session.setEndedAt(parseDateTime(summary.endTime(), session.getEndedAt() != null ? session.getEndedAt() : LocalDateTime.now()));
        session.setDurationSeconds(summary != null ? Math.max(0, (int) Math.round(summary.duration())) : session.getDurationSeconds());
        session.setEngagementState(focusAiImportService.mapState(lastValue(summary.engagementStates())));
        session.setStatus(FocusSessionStatus.STOP_PENDING_IMPORT);
        session.setFinalizationError(trimMessage(exception));
        focusSessionRepository.save(session);
    }

    private LocalDateTime parseDateTime(String raw, LocalDateTime fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return LocalDateTime.parse(raw);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private String trimMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            return "Unknown AI integration failure";
        }
        return message.length() > 400 ? message.substring(0, 400) : message;
    }

    private String lastValue(List<String> values) {
        return values == null || values.isEmpty() ? null : values.get(values.size() - 1);
    }

    private int calculateDurationSeconds(LocalDateTime start, LocalDateTime end) {
        Duration duration = Duration.between(start, end);
        return Math.max(0, (int) duration.getSeconds());
    }

    private void awardLegacyPointsIfEligible(Long userId, FocusSession session, int durationMinutes, int points) {
        if (points <= 0) {
            return;
        }
        pointsLedgerService.awardPoints(
                userId,
                points,
                PointsEntryType.FOCUS_EARNED,
                PointsSourceType.FOCUS_SESSION,
                session.getId(),
                String.format("Focus session reward for %d minutes", durationMinutes)
        );
    }

    private void upsertManualReport(FocusSession session) {
        SessionMetrics metrics = deriveMetrics(session);
        FocusTargetView target = focusTargetResolver.resolve(session);

        SessionReport report = sessionReportRepository.findByFocusSessionId(session.getId())
                .orElseGet(() -> SessionReport.builder().focusSessionId(session.getId()).build());

        report.setFocusTimeSeconds(metrics.focusSeconds);
        report.setDistractionTimeSeconds(metrics.distractionSeconds);
        report.setFatigueTimeSeconds(metrics.fatigueSeconds);
        report.setAwayTimeSeconds(metrics.awaySeconds);
        report.setFocusPercentage(toPercentage(metrics.focusSeconds, metrics.totalSeconds));
        report.setDistractionPercentage(toPercentage(metrics.distractionSeconds, metrics.totalSeconds));
        report.setFatiguePercentage(toPercentage(metrics.fatigueSeconds, metrics.totalSeconds));
        report.setAwayPercentage(toPercentage(metrics.awaySeconds, metrics.totalSeconds));
        report.setAverageEngagement(metrics.averageEngagement);
        report.setPeakEngagement(metrics.peakEngagement);
        report.setMinEngagement(metrics.minEngagement);
        report.setYawnCount(0);
        report.setLookAwayCount(0);
        report.setMovementEvents(0);
        report.setStateTransitions(metrics.stateTransitions);
        report.setReportSource(com.nimvara.focus.model.SessionReportSource.MANUAL);
        report.setSummaryText(buildSummaryText(session, target, metrics));
        report.setAiSummaryJson(null);

        sessionReportRepository.save(report);
    }

    private SessionMetrics deriveMetrics(FocusSession session) {
        int totalSeconds = Math.max(0, session.getDurationSeconds() == null ? 0 : session.getDurationSeconds());
        List<StateMarker> markers = collectStateMarkers(session, totalSeconds);

        if (markers.isEmpty()) {
            markers.add(new StateMarker(0, session.getEngagementState()));
        }

        int focusSeconds = 0;
        int distractionSeconds = 0;
        int fatigueSeconds = 0;
        int awaySeconds = 0;
        long weightedScoreTotal = 0;
        int peak = 0;
        int min = 0;

        for (int index = 0; index < markers.size(); index++) {
            StateMarker current = markers.get(index);
            int startSecond = clampSecond(current.occurredAtSecond, totalSeconds);
            int nextSecond = index + 1 < markers.size()
                    ? clampSecond(markers.get(index + 1).occurredAtSecond, totalSeconds)
                    : totalSeconds;
            int segmentSeconds = Math.max(0, nextSecond - startSecond);

            peak = Math.max(peak, current.state.getScore());
            min = min == 0 ? current.state.getScore() : Math.min(min, current.state.getScore());
            weightedScoreTotal += (long) current.state.getScore() * segmentSeconds;

            switch (current.state) {
                case FOCUSED, NORMAL -> focusSeconds += segmentSeconds;
                case TIRED, DROWSY -> fatigueSeconds += segmentSeconds;
                case DISTRACTED -> distractionSeconds += segmentSeconds;
                case AWAY -> awaySeconds += segmentSeconds;
            }
        }

        BigDecimal averageEngagement = totalSeconds == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf((double) weightedScoreTotal / totalSeconds).setScale(2, RoundingMode.HALF_UP);

        return new SessionMetrics(
                totalSeconds,
                focusSeconds,
                distractionSeconds,
                fatigueSeconds,
                awaySeconds,
                averageEngagement,
                peak,
                min,
                Math.max(0, markers.size() - 1)
        );
    }

    private List<StateMarker> collectStateMarkers(FocusSession session, int totalSeconds) {
        List<SessionEvent> events = sessionEventRepository.findByFocusSessionIdOrderByOccurredAtSecondAscIdAsc(session.getId());
        List<StateMarker> markers = new ArrayList<>();

        for (SessionEvent event : events) {
            if (event.getEngagementState() == null || event.getOccurredAtSecond() == null) {
                continue;
            }
            if (event.getEventType() != SessionEventType.SESSION_STARTED
                    && event.getEventType() != SessionEventType.MANUAL_FOCUS_MARK
                    && event.getEventType() != SessionEventType.MANUAL_BREAK_MARK
                    && event.getEventType() != SessionEventType.STATE_TRANSITION) {
                continue;
            }

            int occurredAt = clampSecond(event.getOccurredAtSecond(), totalSeconds);
            if (!markers.isEmpty()) {
                StateMarker previous = markers.get(markers.size() - 1);
                if (previous.occurredAtSecond == occurredAt && previous.state == event.getEngagementState()) {
                    continue;
                }
                if (previous.occurredAtSecond == occurredAt) {
                    markers.set(markers.size() - 1, new StateMarker(occurredAt, event.getEngagementState()));
                    continue;
                }
                if (previous.state == event.getEngagementState()) {
                    continue;
                }
            }
            markers.add(new StateMarker(occurredAt, event.getEngagementState()));
        }

        if (markers.isEmpty()) {
            markers.add(new StateMarker(0, session.getEngagementState()));
        }
        return markers;
    }

    private int clampSecond(Integer occurredAtSecond, int totalSeconds) {
        if (occurredAtSecond == null) {
            return 0;
        }
        return Math.max(0, Math.min(occurredAtSecond, totalSeconds));
    }

    private BigDecimal toPercentage(int value, int total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(value * 100.0 / total).setScale(2, RoundingMode.HALF_UP);
    }

    private String buildSummaryText(FocusSession session, FocusTargetView target, SessionMetrics metrics) {
        int totalMinutes = metrics.totalSeconds / 60;
        int focusMinutes = metrics.focusSeconds / 60;
        int driftMinutes = (metrics.distractionSeconds + metrics.fatigueSeconds + metrics.awaySeconds) / 60;
        return String.format(
                "Completed %d minute session on %s. Estimated focused time: %d minutes. Drift or break markers: %d minutes. %d manual state changes recorded. Report generated from backend-native tracking.",
                totalMinutes,
                target.getTitle(),
                focusMinutes,
                driftMinutes,
                metrics.stateTransitions
        );
    }

    private void recordEvent(FocusSession session,
                             SessionEventType eventType,
                             Integer occurredAtSecond,
                             String reason,
                             EngagementState engagementState) {
        sessionEventRepository.save(SessionEvent.builder()
                .focusSessionId(session.getId())
                .eventType(eventType)
                .occurredAtSecond(occurredAtSecond)
                .timeLabel(formatTimeLabel(occurredAtSecond))
                .reason(reason)
                .engagementState(engagementState)
                .engagementScore(engagementState == null ? null : BigDecimal.valueOf(engagementState.getScore()))
                .build());
    }

    private String formatTimeLabel(Integer occurredAtSecond) {
        int seconds = occurredAtSecond == null ? 0 : Math.max(0, occurredAtSecond);
        int minutes = seconds / 60;
        int remainder = seconds % 60;
        return String.format("%02d:%02d", minutes, remainder);
    }

    private record ValidatedTarget(Long externalTargetId, Long workspaceModuleId, Long courseEnrollmentId, String targetLabel) {
    }

    private static final class SessionMetrics {
        private final int totalSeconds;
        private final int focusSeconds;
        private final int distractionSeconds;
        private final int fatigueSeconds;
        private final int awaySeconds;
        private final BigDecimal averageEngagement;
        private final int peakEngagement;
        private final int minEngagement;
        private final int stateTransitions;

        private SessionMetrics(int totalSeconds,
                               int focusSeconds,
                               int distractionSeconds,
                               int fatigueSeconds,
                               int awaySeconds,
                               BigDecimal averageEngagement,
                               int peakEngagement,
                               int minEngagement,
                               int stateTransitions) {
            this.totalSeconds = totalSeconds;
            this.focusSeconds = focusSeconds;
            this.distractionSeconds = distractionSeconds;
            this.fatigueSeconds = fatigueSeconds;
            this.awaySeconds = awaySeconds;
            this.averageEngagement = averageEngagement;
            this.peakEngagement = peakEngagement;
            this.minEngagement = minEngagement;
            this.stateTransitions = stateTransitions;
        }
    }

    private record StateMarker(int occurredAtSecond, EngagementState state) {
    }
}
