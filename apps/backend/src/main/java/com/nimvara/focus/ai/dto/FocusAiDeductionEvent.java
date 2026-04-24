package com.nimvara.focus.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FocusAiDeductionEvent(
        @JsonProperty("time") String time,
        @JsonProperty("reason") String reason,
        @JsonProperty("screenshot") String screenshot
) {
}
