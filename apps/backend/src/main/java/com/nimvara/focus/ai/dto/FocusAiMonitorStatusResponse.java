package com.nimvara.focus.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FocusAiMonitorStatusResponse(
        @JsonProperty("session_id") String sessionId,
        @JsonProperty("mode") String mode,
        @JsonProperty("window_mode") String windowMode,
        @JsonProperty("window_visible") boolean windowVisible,
        @JsonProperty("running") boolean running
) {
}
