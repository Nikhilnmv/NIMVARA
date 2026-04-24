package com.nimvara.challenges.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimvara.challenges.model.Challenge;
import com.nimvara.challenges.model.ChallengeCompletion;
import com.nimvara.challenges.model.ChallengeCompletionStatus;
import com.nimvara.challenges.repository.ChallengeCompletionRepository;
import com.nimvara.challenges.repository.ChallengeRepository;
import com.nimvara.focus.event.FocusSessionCompletedEvent;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.SessionReport;
import com.nimvara.focus.repository.FocusSessionRepository;
import com.nimvara.focus.repository.SessionReportRepository;
import com.nimvara.points.model.PointsEntryType;
import com.nimvara.points.model.PointsSourceType;
import com.nimvara.points.service.PointsLedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChallengeEvaluationService {

    private final ChallengeRepository challengeRepository;
    private final ChallengeCompletionRepository challengeCompletionRepository;
    private final FocusSessionRepository focusSessionRepository;
    private final SessionReportRepository sessionReportRepository;
    private final PointsLedgerService pointsLedgerService;
    private final ObjectMapper objectMapper;

    @EventListener
    @Transactional
    public void handleFocusSessionCompleted(FocusSessionCompletedEvent event) {
        log.info("Evaluating challenges for user {} after session {}", event.getUserId(), event.getFocusSessionId());
        
        LocalDateTime now = LocalDateTime.now();
        List<Challenge> activeChallenges = challengeRepository.findByActiveTrueOrderByCreatedAtDesc();

        for (Challenge challenge : activeChallenges) {
            // Check if challenge is within active dates
            if (challenge.getStartsAt() != null && now.isBefore(challenge.getStartsAt())) continue;
            if (challenge.getEndsAt() != null && now.isAfter(challenge.getEndsAt())) continue;

            try {
                evaluateChallenge(challenge, event.getUserId(), event.getFocusSessionId(), now);
            } catch (Exception e) {
                log.error("Failed to evaluate challenge {} for user {}", challenge.getId(), event.getUserId(), e);
            }
        }
    }

    public List<com.nimvara.challenges.dto.ChallengeProgressView> getActiveChallengesWithProgress(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        List<Challenge> activeChallenges = challengeRepository.findByActiveTrueOrderByCreatedAtDesc();
        
        return activeChallenges.stream()
                .filter(challenge -> {
                    if (challenge.getStartsAt() != null && now.isBefore(challenge.getStartsAt())) return false;
                    if (challenge.getEndsAt() != null && now.isAfter(challenge.getEndsAt())) return false;
                    return true;
                })
                .map(challenge -> {
                    try {
                        return calculateProgress(challenge, userId, now).view();
                    } catch (JsonProcessingException e) {
                        log.error("Failed to parse params for challenge {}", challenge.getId());
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    private void evaluateChallenge(Challenge challenge, Long userId, Long sessionId, LocalDateTime now) throws JsonProcessingException {
        ChallengeProgressSnapshot progress = calculateProgress(challenge, userId, now);
        
        if (progress.isCompleted()) {
            String completionKey = progress.completionKey();
            
            if (!challengeCompletionRepository.existsByChallengeIdAndUserIdAndCompletionKey(challenge.getId(), userId, completionKey)) {
                grantCompletion(challenge, userId, sessionId, completionKey);
            }
        }
    }

    private ChallengeProgressSnapshot calculateProgress(Challenge challenge, Long userId, LocalDateTime now) throws JsonProcessingException {
        Map<String, Object> params = parseParameters(challenge.getRuleParameters());
        int windowDays = resolveWindowDays(challenge, params);
        WindowRange window = resolveWindow(challenge, now, windowDays);
        String completionKey = generateCompletionKey(challenge, window);
        
        boolean alreadyCompleted = challengeCompletionRepository.existsByChallengeIdAndUserIdAndCompletionKey(challenge.getId(), userId, completionKey);

        List<FocusSession> recentSessions = focusSessionRepository.findTop100ByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(userId)
                .stream()
                .filter(session -> session.getEndedAt() != null)
                .filter(session -> !session.getEndedAt().isBefore(window.start()))
                .filter(session -> session.getEndedAt().isBefore(window.endExclusive()))
                .toList();
        Map<Long, SessionReport> reportsBySessionId = sessionReportRepository.findByFocusSessionIdIn(
                        recentSessions.stream().map(FocusSession::getId).toList())
                .stream()
                .collect(Collectors.toMap(SessionReport::getFocusSessionId, report -> report));
        
        int currentProgress = 0;
        int targetValue = challenge.getTargetValue();
        boolean completed = false;

        switch (challenge.getChallengeType()) {
            case SESSIONS_COUNT -> {
                int targetSessions = intParam(params, "targetSessions", targetValue);
                currentProgress = recentSessions.size();
                completed = currentProgress >= targetSessions;
                targetValue = targetSessions;
            }
            case FOCUSED_MINUTES -> {
                int targetMinutes = intParam(params, "targetMinutes", targetValue);
                int totalSeconds = 0;
                for (FocusSession session : recentSessions) {
                    SessionReport report = reportsBySessionId.get(session.getId());
                    totalSeconds += report != null ? report.getFocusTimeSeconds() : Optional.ofNullable(session.getDurationSeconds()).orElse(0);
                }
                currentProgress = totalSeconds / 60;
                completed = currentProgress >= targetMinutes;
                targetValue = targetMinutes;
            }
            case CONSECUTIVE_DAYS -> {
                int targetDays = intParam(params, "targetDays", targetValue);
                int minMinutesPerDay = intParam(params, "minMinutesPerDay", 1);
                Map<LocalDate, Integer> dailyFocusMinutes = new HashMap<>();
                for (FocusSession session : recentSessions) {
                    SessionReport report = reportsBySessionId.get(session.getId());
                    int focusMinutes = (report != null ? report.getFocusTimeSeconds() : Optional.ofNullable(session.getDurationSeconds()).orElse(0)) / 60;
                    dailyFocusMinutes.merge(session.getEndedAt().toLocalDate(), focusMinutes, Integer::sum);
                }

                List<LocalDate> qualifyingDays = dailyFocusMinutes.entrySet().stream()
                        .filter(entry -> entry.getValue() >= minMinutesPerDay)
                        .map(Map.Entry::getKey)
                        .sorted()
                        .toList();

                currentProgress = longestStreak(qualifyingDays);
                completed = currentProgress >= targetDays;
                targetValue = targetDays;
            }
            case ENGAGEMENT_THRESHOLD -> {
                int minAverageEngagement = intParam(params, "minAverageEngagement", targetValue);
                int minSessions = intParam(params, "minSessions", 1);
                List<BigDecimal> engagementScores = recentSessions.stream()
                        .map(session -> reportsBySessionId.get(session.getId()))
                        .filter(report -> report != null && report.getAverageEngagement() != null)
                        .map(SessionReport::getAverageEngagement)
                        .toList();
                BigDecimal average = engagementScores.isEmpty()
                        ? BigDecimal.ZERO
                        : engagementScores.stream()
                                .reduce(BigDecimal.ZERO, BigDecimal::add)
                                .divide(BigDecimal.valueOf(engagementScores.size()), 2, java.math.RoundingMode.HALF_UP);
                currentProgress = average.intValue();
                completed = engagementScores.size() >= minSessions && average.compareTo(BigDecimal.valueOf(minAverageEngagement)) >= 0;
                targetValue = minAverageEngagement;
            }
            case LONG_SESSION -> {
                int minSessionMinutes = intParam(params, "minSessionMinutes", targetValue);
                int requiredCount = intParam(params, "requiredCount", challenge.getTargetValue());
                currentProgress = (int) recentSessions.stream()
                        .filter(session -> session.getDurationSeconds() != null)
                        .filter(session -> (session.getDurationSeconds() / 60) >= minSessionMinutes)
                        .count();
                completed = currentProgress >= requiredCount;
                targetValue = requiredCount;
            }
            default -> log.warn("Unsupported automated challenge type: {}", challenge.getChallengeType());
        } // end switch
        
        if (alreadyCompleted) {
            completed = true;
            currentProgress = targetValue;
        }
        
        int percent = targetValue <= 0 ? 0 : Math.min(100, (int) Math.floor((double) currentProgress / targetValue * 100));

        return new ChallengeProgressSnapshot(
                com.nimvara.challenges.dto.ChallengeProgressView.builder()
                        .challengeId(challenge.getId())
                        .title(challenge.getTitle())
                        .description(challenge.getDescription())
                        .type(challenge.getChallengeType())
                        .currentProgress(currentProgress)
                        .targetValue(targetValue)
                        .pointsReward(challenge.getPointsReward())
                        .completed(completed)
                        .progressPercent(percent)
                        .repeatable(Boolean.TRUE.equals(challenge.getRepeatable()))
                        .build(),
                completionKey
        );
    }

    private void grantCompletion(Challenge challenge, Long userId, Long sourceSessionId, String completionKey) {
        ChallengeCompletion completion = ChallengeCompletion.builder()
                .challengeId(challenge.getId())
                .userId(userId)
                .completionKey(completionKey)
                .status(ChallengeCompletionStatus.COMPLETED)
                .sourceType(PointsSourceType.FOCUS_SESSION)
                .sourceId(sourceSessionId)
                .build();
        completion = challengeCompletionRepository.save(completion);

        var ledger = pointsLedgerService.awardPoints(
                userId,
                challenge.getPointsReward(),
                PointsEntryType.CHALLENGE_EARNED,
                PointsSourceType.CHALLENGE_COMPLETION,
                completion.getId(),
                "Completed challenge: " + challenge.getTitle() + " (" + completionKey + ")"
        );
        completion.setPointsLedgerId(ledger.getId());
        challengeCompletionRepository.save(completion);

        log.info("Granted completion for challenge {} to user {}, Points: {}, Key: {}", 
                 challenge.getId(), userId, challenge.getPointsReward(), completionKey);
    }

    private Map<String, Object> parseParameters(String ruleParametersJson) throws JsonProcessingException {
        if (ruleParametersJson == null || ruleParametersJson.isBlank()) {
            return Map.of();
        }
        return objectMapper.readValue(ruleParametersJson, new TypeReference<Map<String, Object>>() {});
    }

    private String generateCompletionKey(Challenge challenge, WindowRange window) {
        if (!Boolean.TRUE.equals(challenge.getRepeatable())) {
            return "ONE_TIME";
        }
        return window.start().toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
                + ":"
                + window.endExclusive().minusSeconds(1).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE);
    }

    private int resolveWindowDays(Challenge challenge, Map<String, Object> params) {
        if (params.containsKey("windowDays")) {
            return Math.max(1, intParam(params, "windowDays", 1));
        }
        if (challenge.getStartsAt() != null && challenge.getEndsAt() != null) {
            return (int) Math.max(1, ChronoUnit.DAYS.between(challenge.getStartsAt().toLocalDate(), challenge.getEndsAt().toLocalDate()) + 1);
        }
        return 1;
    }

    private WindowRange resolveWindow(Challenge challenge, LocalDateTime now, int windowDays) {
        LocalDateTime scheduledAnchor = challenge.getStartsAt() != null
                ? challenge.getStartsAt().toLocalDate().atStartOfDay()
                : challenge.getCreatedAt() != null
                ? challenge.getCreatedAt().toLocalDate().atStartOfDay()
                : now.toLocalDate().atStartOfDay();

        if (!Boolean.TRUE.equals(challenge.getRepeatable())) {
            LocalDateTime start = challenge.getStartsAt() != null
                    ? challenge.getStartsAt().toLocalDate().atStartOfDay()
                    : now.minusDays(windowDays - 1L).toLocalDate().atStartOfDay();
            LocalDateTime endExclusive = challenge.getEndsAt() != null ? challenge.getEndsAt().plusSeconds(1) : start.plusDays(windowDays);
            return new WindowRange(start, endExclusive);
        }

        long daysSinceAnchor = Math.max(0, ChronoUnit.DAYS.between(scheduledAnchor.toLocalDate(), now.toLocalDate()));
        long bucketIndex = daysSinceAnchor / windowDays;
        LocalDateTime start = scheduledAnchor.plusDays(bucketIndex * (long) windowDays);
        LocalDateTime endExclusive = start.plusDays(windowDays);
        if (challenge.getEndsAt() != null && endExclusive.isAfter(challenge.getEndsAt().plusSeconds(1))) {
            endExclusive = challenge.getEndsAt().plusSeconds(1);
        }
        return new WindowRange(start, endExclusive);
    }

    private int intParam(Map<String, Object> params, String key, int fallback) {
        Object value = params.get(key);
        if (value == null) {
            return fallback;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(value.toString());
    }

    private int longestStreak(List<LocalDate> qualifyingDays) {
        if (qualifyingDays.isEmpty()) {
            return 0;
        }
        int longest = 1;
        int current = 1;
        for (int index = 1; index < qualifyingDays.size(); index++) {
            if (qualifyingDays.get(index - 1).plusDays(1).equals(qualifyingDays.get(index))) {
                current++;
            } else {
                current = 1;
            }
            longest = Math.max(longest, current);
        }
        return longest;
    }

    private record WindowRange(LocalDateTime start, LocalDateTime endExclusive) {}

    private record ChallengeProgressSnapshot(com.nimvara.challenges.dto.ChallengeProgressView view,
                                             String completionKey) {
        boolean isCompleted() {
            return view.isCompleted();
        }
    }
}
