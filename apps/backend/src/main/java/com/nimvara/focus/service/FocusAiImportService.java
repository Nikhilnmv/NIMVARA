package com.nimvara.focus.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimvara.focus.ai.FocusAiClient;
import com.nimvara.focus.ai.FocusAiClientException;
import com.nimvara.focus.ai.dto.FocusAiDeductionEvent;
import com.nimvara.focus.ai.dto.FocusAiScreenshotEvent;
import com.nimvara.focus.ai.dto.FocusAiSummaryResponse;
import com.nimvara.focus.ai.dto.FocusAiTimelineResponse;
import com.nimvara.focus.dto.FocusTargetView;
import com.nimvara.focus.model.EngagementState;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.SessionEvent;
import com.nimvara.focus.model.SessionEventType;
import com.nimvara.focus.model.SessionReport;
import com.nimvara.focus.model.SessionReportSource;
import com.nimvara.focus.model.SessionScreenshot;
import com.nimvara.focus.repository.SessionEventRepository;
import com.nimvara.focus.repository.SessionReportRepository;
import com.nimvara.focus.repository.SessionScreenshotRepository;
import com.nimvara.storage.FileSystemStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FocusAiImportService {

    private static final DateTimeFormatter TIME_LABEL_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final SessionReportRepository sessionReportRepository;
    private final SessionEventRepository sessionEventRepository;
    private final SessionScreenshotRepository sessionScreenshotRepository;
    private final FileSystemStorageService fileSystemStorageService;
    private final FocusAiClient focusAiClient;
    private final FocusTargetResolver focusTargetResolver;
    private final ObjectMapper objectMapper;

    @Transactional
    public ImportedFocusSessionData importSessionAnalytics(FocusSession session,
                                                           FocusAiSummaryResponse summary,
                                                           FocusAiTimelineResponse timeline) {
        sessionEventRepository.deleteByFocusSessionId(session.getId());
        sessionScreenshotRepository.deleteByFocusSessionId(session.getId());

        FocusTargetView target = focusTargetResolver.resolve(session);
        LocalDateTime startedAt = parseDateTime(summary.startTime(), session.getStartedAt());
        LocalDateTime endedAt = parseDateTime(summary.endTime(), session.getEndedAt() != null ? session.getEndedAt() : LocalDateTime.now());
        int durationSeconds = positiveSeconds(summary.duration(), startedAt, endedAt);

        Map<String, SessionScreenshot> screenshotsByFilename = importScreenshots(session, summary.screenshots(), startedAt);
        List<SessionEvent> timelineEvents = buildTimelineEvents(session, summary, timeline, screenshotsByFilename, startedAt, durationSeconds);
        if (!timelineEvents.isEmpty()) {
            sessionEventRepository.saveAll(timelineEvents);
        }

        SessionReport report = sessionReportRepository.findByFocusSessionId(session.getId())
                .orElseGet(() -> SessionReport.builder().focusSessionId(session.getId()).build());
        report.setFocusTimeSeconds(seconds(summary.focusTime()));
        report.setDistractionTimeSeconds(seconds(summary.distractionTime()));
        report.setFatigueTimeSeconds(seconds(summary.fatigueTime()));
        report.setAwayTimeSeconds(seconds(summary.awayTime()));
        report.setFocusPercentage(percentage(summary.focusPercentage()));
        report.setDistractionPercentage(percentage(summary.distractionPercentage()));
        report.setFatiguePercentage(percentage(summary.fatiguePercentage()));
        report.setAwayPercentage(percentage(summary.awayPercentage()));
        report.setAverageEngagement(decimal(summary.averageEngagement()));
        report.setPeakEngagement(summary.peakEngagement());
        report.setMinEngagement(summary.minEngagement());
        report.setYawnCount(summary.yawnCount());
        report.setLookAwayCount(summary.lookAwayCount());
        report.setMovementEvents(summary.movementEvents());
        report.setStateTransitions(summary.stateTransitions());
        report.setReportSource(SessionReportSource.AI_ENRICHED);
        report.setSummaryText(buildSummaryText(target, summary));
        report.setAiSummaryJson(writeRawJson(summary));
        sessionReportRepository.save(report);

        EngagementState lastState = deriveLastState(summary, timeline);
        return new ImportedFocusSessionData(startedAt, endedAt, durationSeconds, lastState);
    }

    private Map<String, SessionScreenshot> importScreenshots(FocusSession session,
                                                             List<FocusAiScreenshotEvent> screenshotEvents,
                                                             LocalDateTime startedAt) {
        Map<String, SessionScreenshot> screenshots = new HashMap<>();
        if (screenshotEvents == null || screenshotEvents.isEmpty()) {
            return screenshots;
        }

        for (FocusAiScreenshotEvent screenshotEvent : screenshotEvents) {
            byte[] imageBytes = focusAiClient.downloadScreenshot(session.getAiSessionId(), screenshotEvent);
            String filename = focusAiClient.screenshotFilename(screenshotEvent.imagePath());
            String relativePath = fileSystemStorageService.store(
                    new ByteArrayInputStream(imageBytes),
                    filename,
                    "focus-screenshots/user-" + session.getUserId() + "/session-" + session.getId()
            );

            SessionScreenshot screenshot = sessionScreenshotRepository.save(SessionScreenshot.builder()
                    .focusSessionId(session.getId())
                    .occurredAtSecond(toOccurredAtSecond(startedAt, screenshotEvent.time(), null))
                    .timeLabel(screenshotEvent.time())
                    .reason(screenshotEvent.reason())
                    .imagePath(relativePath)
                    .build());
            screenshots.put(filename, screenshot);
        }
        return screenshots;
    }

    private List<SessionEvent> buildTimelineEvents(FocusSession session,
                                                   FocusAiSummaryResponse summary,
                                                   FocusAiTimelineResponse timeline,
                                                   Map<String, SessionScreenshot> screenshotsByFilename,
                                                   LocalDateTime startedAt,
                                                   int durationSeconds) {
        List<SessionEvent> events = new ArrayList<>();
        EngagementState firstState = deriveFirstState(summary, timeline);
        EngagementState lastState = deriveLastState(summary, timeline);

        events.add(SessionEvent.builder()
                .focusSessionId(session.getId())
                .eventType(SessionEventType.SESSION_STARTED)
                .occurredAtSecond(0)
                .timeLabel("00:00")
                .reason("AI-backed focus session started")
                .engagementState(firstState)
                .engagementScore(firstState == null ? null : BigDecimal.valueOf(firstState.getScore()))
                .build());

        List<String> timestamps = timeline != null && timeline.timestamps() != null ? timeline.timestamps() : List.of();
        List<Double> scores = timeline != null && timeline.engagementScores() != null ? timeline.engagementScores() : List.of();
        List<String> states = timeline != null && timeline.engagementStates() != null ? timeline.engagementStates() : List.of();
        String previousState = null;
        for (int i = 0; i < Math.min(timestamps.size(), states.size()); i++) {
            String currentState = states.get(i);
            if (currentState == null || currentState.equals(previousState)) {
                previousState = currentState;
                continue;
            }
            Integer occurredAtSecond = toOccurredAtSecond(startedAt, timestamps.get(i), durationSeconds);
            events.add(SessionEvent.builder()
                    .focusSessionId(session.getId())
                    .eventType(SessionEventType.STATE_TRANSITION)
                    .occurredAtSecond(occurredAtSecond)
                    .timeLabel(formatTimeLabel(occurredAtSecond))
                    .reason("AI detected state change to " + currentState)
                    .engagementState(mapState(currentState))
                    .engagementScore(i < scores.size() && scores.get(i) != null ? decimal(scores.get(i)) : null)
                    .build());
            previousState = currentState;
        }

        if (summary.deductionEvents() != null) {
            for (FocusAiDeductionEvent deductionEvent : summary.deductionEvents()) {
                SessionScreenshot screenshot = screenshotByPath(screenshotsByFilename, deductionEvent.screenshot());
                Integer occurredAtSecond = toOccurredAtSecond(startedAt, deductionEvent.time(), durationSeconds);
                events.add(SessionEvent.builder()
                        .focusSessionId(session.getId())
                        .screenshotId(screenshot != null ? screenshot.getId() : null)
                        .eventType(SessionEventType.DEDUCTION)
                        .occurredAtSecond(occurredAtSecond)
                        .timeLabel(deductionEvent.time())
                        .reason(deductionEvent.reason())
                        .build());
            }
        }

        if (summary.screenshots() != null) {
            for (FocusAiScreenshotEvent screenshotEvent : summary.screenshots()) {
                SessionScreenshot screenshot = screenshotByPath(screenshotsByFilename, screenshotEvent.imagePath());
                Integer occurredAtSecond = toOccurredAtSecond(startedAt, screenshotEvent.time(), durationSeconds);
                events.add(SessionEvent.builder()
                        .focusSessionId(session.getId())
                        .screenshotId(screenshot != null ? screenshot.getId() : null)
                        .eventType(SessionEventType.SCREENSHOT)
                        .occurredAtSecond(occurredAtSecond)
                        .timeLabel(screenshotEvent.time())
                        .reason(screenshotEvent.reason())
                        .build());
            }
        }

        events.add(SessionEvent.builder()
                .focusSessionId(session.getId())
                .eventType(SessionEventType.SESSION_STOPPED)
                .occurredAtSecond(durationSeconds)
                .timeLabel(formatTimeLabel(durationSeconds))
                .reason("AI session stopped")
                .engagementState(lastState)
                .engagementScore(lastState == null ? null : BigDecimal.valueOf(lastState.getScore()))
                .build());
        events.add(SessionEvent.builder()
                .focusSessionId(session.getId())
                .eventType(SessionEventType.SESSION_COMPLETED)
                .occurredAtSecond(durationSeconds)
                .timeLabel(formatTimeLabel(durationSeconds))
                .reason("AI summary imported into Nimvara")
                .engagementState(lastState)
                .engagementScore(lastState == null ? null : BigDecimal.valueOf(lastState.getScore()))
                .build());
        events.add(SessionEvent.builder()
                .focusSessionId(session.getId())
                .eventType(SessionEventType.AI_IMPORT_COMPLETED)
                .occurredAtSecond(durationSeconds)
                .timeLabel(formatTimeLabel(durationSeconds))
                .reason("AI timeline, report, and screenshots imported")
                .engagementState(lastState)
                .engagementScore(lastState == null ? null : BigDecimal.valueOf(lastState.getScore()))
                .build());

        return events;
    }

    private SessionScreenshot screenshotByPath(Map<String, SessionScreenshot> screenshotsByFilename, String imagePath) {
        if (imagePath == null) {
            return null;
        }
        return screenshotsByFilename.get(focusAiClient.screenshotFilename(imagePath));
    }

    private String buildSummaryText(FocusTargetView target, FocusAiSummaryResponse summary) {
        return String.format(
                "AI tracked %d minute session on %s. Focused %d minutes, distracted %d minutes, away %d minutes, average engagement %.0f%%, and %d deduction events were recorded.",
                seconds(summary.duration()) / 60,
                target.getTitle(),
                seconds(summary.focusTime()) / 60,
                seconds(summary.distractionTime()) / 60,
                seconds(summary.awayTime()) / 60,
                summary.averageEngagement(),
                summary.deductionEvents() != null ? summary.deductionEvents().size() : 0
        );
    }

    private String writeRawJson(FocusAiSummaryResponse summary) {
        try {
            return objectMapper.writeValueAsString(summary);
        } catch (JsonProcessingException exception) {
            throw new FocusAiClientException("Failed to serialize AI summary JSON", exception);
        }
    }

    private LocalDateTime parseDateTime(String raw, LocalDateTime fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return LocalDateTime.parse(raw);
        } catch (DateTimeParseException ignored) {
            return fallback;
        }
    }

    private Integer toOccurredAtSecond(LocalDateTime startedAt, String timeLabel, Integer fallback) {
        if (timeLabel == null || timeLabel.isBlank() || startedAt == null) {
            return fallback;
        }
        try {
            LocalTime localTime = LocalTime.parse(timeLabel, TIME_LABEL_FORMAT);
            LocalDateTime eventTime = LocalDateTime.of(LocalDate.from(startedAt), localTime);
            if (eventTime.isBefore(startedAt)) {
                eventTime = eventTime.plusDays(1);
            }
            return Math.max(0, (int) Duration.between(startedAt, eventTime).getSeconds());
        } catch (DateTimeParseException ignored) {
            return fallback;
        }
    }

    private int positiveSeconds(double durationSeconds, LocalDateTime startedAt, LocalDateTime endedAt) {
        int rounded = seconds(durationSeconds);
        if (rounded > 0) {
            return rounded;
        }
        return Math.max(0, (int) Duration.between(startedAt, endedAt).getSeconds());
    }

    private int seconds(double value) {
        return Math.max(0, (int) Math.round(value));
    }

    private BigDecimal percentage(double value) {
        return decimal(value).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal decimal(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private String formatTimeLabel(Integer occurredAtSecond) {
        int seconds = occurredAtSecond == null ? 0 : Math.max(0, occurredAtSecond);
        int minutes = seconds / 60;
        int remainder = seconds % 60;
        return String.format("%02d:%02d", minutes, remainder);
    }

    private EngagementState deriveFirstState(FocusAiSummaryResponse summary, FocusAiTimelineResponse timeline) {
        if (timeline != null && timeline.engagementStates() != null && !timeline.engagementStates().isEmpty()) {
            return mapState(timeline.engagementStates().getFirst());
        }
        if (summary.engagementStates() != null && !summary.engagementStates().isEmpty()) {
            return mapState(summary.engagementStates().getFirst());
        }
        return EngagementState.NORMAL;
    }

    private EngagementState deriveLastState(FocusAiSummaryResponse summary, FocusAiTimelineResponse timeline) {
        if (timeline != null && timeline.engagementStates() != null && !timeline.engagementStates().isEmpty()) {
            return mapState(timeline.engagementStates().getLast());
        }
        if (summary.engagementStates() != null && !summary.engagementStates().isEmpty()) {
            return mapState(summary.engagementStates().getLast());
        }
        return EngagementState.NORMAL;
    }

    public EngagementState mapState(String rawState) {
        if (rawState == null || rawState.isBlank()) {
            return EngagementState.NORMAL;
        }
        try {
            return EngagementState.valueOf(rawState.trim().toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return EngagementState.NORMAL;
        }
    }

    public record ImportedFocusSessionData(
            LocalDateTime startedAt,
            LocalDateTime endedAt,
            int durationSeconds,
            EngagementState lastState
    ) {
    }
}
