package com.nimvara.focus.service;

import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.FocusSessionStatus;
import com.nimvara.focus.repository.FocusSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Scheduled task that auto-completes focus sessions that have been ACTIVE
 * for longer than the maximum allowed duration. This prevents users from
 * being permanently locked out of starting new sessions if their browser
 * closes mid-session or the server crashes.
 *
 * <p>The {@code uq_focus_sessions_active_user} unique constraint prevents
 * a user from having more than one active session, so orphaned sessions
 * must be cleaned up to restore normal operation.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OrphanedSessionCleanupTask {

    private final FocusSessionRepository focusSessionRepository;

    /**
     * Maximum duration (in hours) before an active session is considered orphaned.
     */
    private static final int MAX_SESSION_HOURS = 4;

    /**
     * Runs every hour to find and auto-complete orphaned sessions.
     */
    @Scheduled(fixedRate = 3600_000) // every 60 minutes
    @Transactional
    public void cleanupOrphanedSessions() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(MAX_SESSION_HOURS);

        List<FocusSession> orphaned = focusSessionRepository
                .findByStatusAndStartedAtBefore(FocusSessionStatus.ACTIVE, cutoff);

        if (orphaned.isEmpty()) {
            return;
        }

        log.warn("Found {} orphaned active session(s) older than {} hours. Auto-completing.",
                orphaned.size(), MAX_SESSION_HOURS);

        for (FocusSession session : orphaned) {
            session.setEndedAt(LocalDateTime.now());
            session.setStatus(FocusSessionStatus.COMPLETED);
            if (session.getDurationSeconds() == null && session.getStartedAt() != null) {
                long seconds = java.time.Duration.between(session.getStartedAt(), session.getEndedAt()).getSeconds();
                session.setDurationSeconds((int) Math.min(seconds, Integer.MAX_VALUE));
            }
            session.setFinalizationError("Auto-completed by orphaned session cleanup (exceeded " + MAX_SESSION_HOURS + "h limit)");
            focusSessionRepository.save(session);
            log.info("Auto-completed orphaned session id={} for user={} (started at {})",
                    session.getId(), session.getUserId(), session.getStartedAt());
        }
    }
}
