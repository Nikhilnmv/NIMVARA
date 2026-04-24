package com.nimvara.focus.ai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FocusAiMonitorModeRequest(
        @JsonProperty("window_mode") String windowMode
) {
}
