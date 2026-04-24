package com.nimvara.focus.model;

public enum FocusMonitorMode {
    HIDDEN("headless", "hidden"),
    WINDOWED_SMALL("gui", "small"),
    WINDOWED_FULLSCREEN("gui", "fullscreen");

    private final String aiMode;
    private final String aiWindowMode;

    FocusMonitorMode(String aiMode, String aiWindowMode) {
        this.aiMode = aiMode;
        this.aiWindowMode = aiWindowMode;
    }

    public String getAiMode() {
        return aiMode;
    }

    public String getAiWindowMode() {
        return aiWindowMode;
    }

    public static FocusMonitorMode fromConfig(String configuredMode) {
        if (configuredMode == null || configuredMode.isBlank()) {
            return WINDOWED_SMALL;
        }
        return switch (configuredMode.trim().toLowerCase()) {
            case "headless", "hidden" -> HIDDEN;
            case "fullscreen", "gui-fullscreen" -> WINDOWED_FULLSCREEN;
            case "gui", "small", "windowed", "gui-small" -> WINDOWED_SMALL;
            default -> WINDOWED_SMALL;
        };
    }

    public static FocusMonitorMode fromAi(String aiMode, String aiWindowMode) {
        if ("fullscreen".equalsIgnoreCase(aiWindowMode)) {
            return WINDOWED_FULLSCREEN;
        }
        if ("small".equalsIgnoreCase(aiWindowMode)) {
            return WINDOWED_SMALL;
        }
        if ("hidden".equalsIgnoreCase(aiWindowMode) || "headless".equalsIgnoreCase(aiMode)) {
            return HIDDEN;
        }
        return WINDOWED_SMALL;
    }
}
