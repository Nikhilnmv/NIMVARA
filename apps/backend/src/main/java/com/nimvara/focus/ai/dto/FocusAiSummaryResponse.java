package com.nimvara.focus.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FocusAiSummaryResponse(
        @JsonProperty("session_id") String sessionId,
        @JsonProperty("start_time") String startTime,
        @JsonProperty("end_time") String endTime,
        @JsonProperty("duration") double duration,
        @JsonProperty("duration_formatted") String durationFormatted,
        @JsonProperty("focus_time") double focusTime,
        @JsonProperty("distraction_time") double distractionTime,
        @JsonProperty("fatigue_time") double fatigueTime,
        @JsonProperty("away_time") double awayTime,
        @JsonProperty("focus_percentage") double focusPercentage,
        @JsonProperty("distraction_percentage") double distractionPercentage,
        @JsonProperty("fatigue_percentage") double fatiguePercentage,
        @JsonProperty("away_percentage") double awayPercentage,
        @JsonProperty("average_engagement") double averageEngagement,
        @JsonProperty("peak_engagement") int peakEngagement,
        @JsonProperty("min_engagement") int minEngagement,
        @JsonProperty("yawn_count") int yawnCount,
        @JsonProperty("look_away_count") int lookAwayCount,
        @JsonProperty("movement_events") int movementEvents,
        @JsonProperty("state_transitions") int stateTransitions,
        @JsonProperty("deduction_events") List<FocusAiDeductionEvent> deductionEvents,
        @JsonProperty("screenshots") List<FocusAiScreenshotEvent> screenshots,
        @JsonProperty("engagement_scores") List<Double> engagementScores,
        @JsonProperty("engagement_states") List<String> engagementStates
) {
}
