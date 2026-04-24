package com.nimvara.common.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Common date/time utility methods.
 */
public final class DateTimeUtil {

    private static final DateTimeFormatter DISPLAY_FORMATTER =
            DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    private DateTimeUtil() {
        // Utility class — no instantiation
    }

    /**
     * Formats a LocalDateTime to a human-readable display string.
     */
    public static String formatForDisplay(LocalDateTime dateTime) {
        if (dateTime == null) return "";
        return dateTime.format(DISPLAY_FORMATTER);
    }
}
