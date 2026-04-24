package com.nimvara.focus.ai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FocusAiStartSessionRequest(
        @JsonProperty("user_id") Long userId,
        @JsonProperty("target_type") String targetType,
        @JsonProperty("target_id") Long targetId,
        @JsonProperty("target_label") String targetLabel,
        @JsonProperty("mode") String mode,
        @JsonProperty("window_mode") String windowMode
) {
}
