package com.nimvara.focus.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FocusAiScreenshotEvent(
        @JsonProperty("time") String time,
        @JsonProperty("reason") String reason,
        @JsonProperty("image_path") String imagePath
) {
}
