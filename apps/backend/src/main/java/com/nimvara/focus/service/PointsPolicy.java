package com.nimvara.focus.service;

import com.nimvara.focus.model.EngagementState;
import org.springframework.stereotype.Component;

/**
 * Calculates points awarded for focus sessions based on duration and engagement.
 */
@Component
public class PointsPolicy {

    private static final int MIN_DURATION_FOR_POINTS = 5;
    private static final int BASE_POINTS_PER_MINUTE = 2;

    /**
     * Compute points for a session.
     * Formula: base = durationMinutes * 2, then apply engagement multiplier.
     * Returns 0 if duration < 5 minutes.
     */
    public int computePoints(int durationMinutes, EngagementState engagementState) {
        if (durationMinutes < MIN_DURATION_FOR_POINTS) {
            return 0;
        }

        double base = durationMinutes * BASE_POINTS_PER_MINUTE;
        double multiplier = engagementState.getMultiplier();
        return (int) Math.round(base * multiplier);
    }
}
