package com.nimvara.admin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimvara.admin.dto.ChallengeForm;
import com.nimvara.challenges.model.Challenge;
import com.nimvara.challenges.model.ChallengeType;
import com.nimvara.challenges.repository.ChallengeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.validation.Errors;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminChallengeService {

    private final ChallengeRepository challengeRepository;
    private final ObjectMapper objectMapper;

    public List<Challenge> listChallenges() {
        return challengeRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    public ChallengeForm newForm() {
        return ChallengeForm.builder()
                .active(true)
                .repeatable(false)
                .windowDays(1)
                .requiredCount(1)
                .build();
    }

    public Challenge getChallenge(Long id) {
        return challengeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid challenge Id:" + id));
    }

    public ChallengeForm toForm(Challenge challenge) {
        Map<String, Object> params = parseParams(challenge.getRuleParameters());
        return ChallengeForm.builder()
                .title(challenge.getTitle())
                .description(challenge.getDescription())
                .challengeType(challenge.getChallengeType())
                .targetValue(challenge.getTargetValue())
                .pointsReward(challenge.getPointsReward())
                .startsAt(challenge.getStartsAt())
                .endsAt(challenge.getEndsAt())
                .active(Boolean.TRUE.equals(challenge.getActive()))
                .repeatable(Boolean.TRUE.equals(challenge.getRepeatable()))
                .windowDays(intParam(params, "windowDays", 1))
                .targetSessions(intParam(params, "targetSessions", null))
                .targetMinutes(intParam(params, "targetMinutes", null))
                .minSessionMinutes(intParam(params, "minSessionMinutes", null))
                .requiredCount(intParam(params, "requiredCount", 1))
                .targetDays(intParam(params, "targetDays", null))
                .minMinutesPerDay(intParam(params, "minMinutesPerDay", null))
                .minAverageEngagement(intParam(params, "minAverageEngagement", null))
                .minSessions(intParam(params, "minSessions", null))
                .build();
    }

    public Challenge createChallenge(ChallengeForm form) {
        Challenge challenge = new Challenge();
        applyForm(challenge, form);
        return challengeRepository.save(challenge);
    }

    public Challenge updateChallenge(Long id, ChallengeForm form) {
        Challenge challenge = getChallenge(id);
        applyForm(challenge, form);
        return challengeRepository.save(challenge);
    }

    public void archiveChallenge(Long id) {
        Challenge challenge = getChallenge(id);
        challenge.setActive(false);
        challengeRepository.save(challenge);
    }

    public void validate(ChallengeForm form, Errors errors) {
        if (form.getStartsAt() != null && form.getEndsAt() != null && form.getEndsAt().isBefore(form.getStartsAt())) {
            errors.rejectValue("endsAt", "challenge.endsAt.beforeStartsAt", "End time must be after start time.");
        }

        if (form.getChallengeType() == null) {
            return;
        }

        requireWindowDays(form, errors);

        switch (form.getChallengeType()) {
            case SESSIONS_COUNT -> requirePositive(form.getTargetSessions(), "targetSessions", "Target sessions are required.", errors);
            case FOCUSED_MINUTES -> requirePositive(form.getTargetMinutes(), "targetMinutes", "Target minutes are required.", errors);
            case CONSECUTIVE_DAYS -> {
                requirePositive(form.getTargetDays(), "targetDays", "Target days are required.", errors);
                requirePositive(form.getMinMinutesPerDay(), "minMinutesPerDay", "Minutes per day are required.", errors);
            }
            case ENGAGEMENT_THRESHOLD -> {
                requirePositive(form.getMinSessions(), "minSessions", "Minimum sessions are required.", errors);
                if (form.getMinAverageEngagement() == null || form.getMinAverageEngagement() < 0 || form.getMinAverageEngagement() > 100) {
                    errors.rejectValue("minAverageEngagement", "challenge.minAverageEngagement.invalid", "Engagement threshold must be between 0 and 100.");
                }
            }
            case LONG_SESSION -> {
                requirePositive(form.getMinSessionMinutes(), "minSessionMinutes", "Minimum session minutes are required.", errors);
                requirePositive(form.getRequiredCount(), "requiredCount", "Required count is required.", errors);
            }
        }
    }

    private void requireWindowDays(ChallengeForm form, Errors errors) {
        if (form.getWindowDays() == null || form.getWindowDays() < 1) {
            errors.rejectValue("windowDays", "challenge.windowDays.invalid", "Window days must be at least 1.");
        }
    }

    private void requirePositive(Integer value, String field, String message, Errors errors) {
        if (value == null || value < 1) {
            errors.rejectValue(field, "challenge.param.required", message);
        }
    }

    private void applyForm(Challenge challenge, ChallengeForm form) {
        challenge.setTitle(form.getTitle().trim());
        challenge.setDescription(form.getDescription());
        challenge.setChallengeType(form.getChallengeType());
        challenge.setTargetValue(form.getTargetValue());
        challenge.setPointsReward(form.getPointsReward());
        challenge.setStartsAt(form.getStartsAt());
        challenge.setEndsAt(form.getEndsAt());
        challenge.setActive(Boolean.TRUE.equals(form.getActive()));
        challenge.setRepeatable(Boolean.TRUE.equals(form.getRepeatable()));
        challenge.setRuleParameters(writeParams(buildRuleParameters(form)));
    }

    private Map<String, Object> buildRuleParameters(ChallengeForm form) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("windowDays", defaultIfNull(form.getWindowDays(), 1));
        switch (form.getChallengeType()) {
            case SESSIONS_COUNT -> params.put("targetSessions", form.getTargetSessions());
            case FOCUSED_MINUTES -> params.put("targetMinutes", form.getTargetMinutes());
            case CONSECUTIVE_DAYS -> {
                params.put("targetDays", form.getTargetDays());
                params.put("minMinutesPerDay", form.getMinMinutesPerDay());
            }
            case ENGAGEMENT_THRESHOLD -> {
                params.put("minAverageEngagement", form.getMinAverageEngagement());
                params.put("minSessions", form.getMinSessions());
            }
            case LONG_SESSION -> {
                params.put("minSessionMinutes", form.getMinSessionMinutes());
                params.put("requiredCount", defaultIfNull(form.getRequiredCount(), 1));
            }
        }
        return params;
    }

    private Integer defaultIfNull(Integer value, Integer defaultValue) {
        return value == null ? defaultValue : value;
    }

    private Map<String, Object> parseParams(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Failed to parse challenge rule parameters", exception);
        }
    }

    private String writeParams(Map<String, Object> params) {
        try {
            return objectMapper.writeValueAsString(params);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Failed to serialize challenge rule parameters", exception);
        }
    }

    private Integer intParam(Map<String, Object> params, String key, Integer fallback) {
        Object value = params.get(key);
        if (value == null) {
            return fallback;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(value.toString());
    }
}
