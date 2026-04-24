package com.nimvara.focus.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FocusAiTimelineResponse(
        @JsonProperty("session_id") String sessionId,
        @JsonProperty("timestamps") List<String> timestamps,
        @JsonProperty("engagement_scores") List<Double> engagementScores,
        @JsonProperty("engagement_states") List<String> engagementStates
) {
}
