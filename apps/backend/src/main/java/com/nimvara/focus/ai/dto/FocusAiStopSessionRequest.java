package com.nimvara.focus.ai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FocusAiStopSessionRequest(@JsonProperty("session_id") String sessionId) {
}
