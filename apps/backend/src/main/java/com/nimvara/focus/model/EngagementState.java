package com.nimvara.focus.model;

/**
 * Current engagement state for a focus session.
 */
public enum EngagementState {
    FOCUSED(95),
    NORMAL(82),
    TIRED(65),
    DROWSY(48),
    DISTRACTED(35),
    AWAY(10);

    private final int score;

    EngagementState(int score) {
        this.score = score;
    }

    public int getScore() {
        return score;
    }

    public String getFeedback() {
        return switch (this) {
            case FOCUSED -> "You're in flow. Keep going.";
            case NORMAL -> "Steady pace. Keep the momentum up.";
            case TIRED -> "Take a 2 minute reset soon.";
            case DROWSY -> "Energy is dipping. Step away for a short reset.";
            case DISTRACTED -> "Try removing one distraction and restart.";
            case AWAY -> "You stepped away from the session.";
        };
    }

    public double getMultiplier() {
        return switch (this) {
            case FOCUSED -> 1.2;
            case NORMAL -> 1.1;
            case TIRED -> 1.0;
            case DROWSY -> 0.85;
            case DISTRACTED -> 0.7;
            case AWAY -> 0.4;
        };
    }
}
