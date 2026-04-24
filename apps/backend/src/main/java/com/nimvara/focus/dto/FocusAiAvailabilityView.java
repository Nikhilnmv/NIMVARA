package com.nimvara.focus.dto;

import lombok.Builder;
import lombok.Value;

import java.util.List;

@Value
@Builder
public class FocusAiAvailabilityView {
    boolean enabled;
    boolean reachable;
    boolean ready;
    String status;
    String message;
    String pythonVersion;
    List<String> missingDependencies;
}
