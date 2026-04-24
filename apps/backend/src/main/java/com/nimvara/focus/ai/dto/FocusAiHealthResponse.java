package com.nimvara.focus.ai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record FocusAiHealthResponse(
        @JsonProperty("status") String status,
        @JsonProperty("service") String service,
        @JsonProperty("ready") boolean ready,
        @JsonProperty("message") String message,
        @JsonProperty("python_version") String pythonVersion,
        @JsonProperty("missing_dependencies") List<String> missingDependencies
) {
}
