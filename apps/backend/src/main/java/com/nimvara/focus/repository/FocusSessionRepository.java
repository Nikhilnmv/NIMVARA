package com.nimvara.focus.repository;

import com.nimvara.focus.model.FocusSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link FocusSession} persistence operations.
 */
@Repository
public interface FocusSessionRepository extends JpaRepository<FocusSession, Long> {

    List<FocusSession> findByUserIdOrderByStartedAtDesc(Long userId);

    List<FocusSession> findByWorkspaceModuleIdOrderByStartedAtDesc(Long workspaceModuleId);

    Optional<FocusSession> findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(Long userId);

    Optional<FocusSession> findByAiSessionId(String aiSessionId);

    List<FocusSession> findTop3ByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(Long userId);

    List<FocusSession> findTop10ByUserIdOrderByStartedAtDesc(Long userId);

    List<FocusSession> findTop10ByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(Long userId);

    List<FocusSession> findByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(Long userId);

    List<FocusSession> findTop100ByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(Long userId);

    List<FocusSession> findAllByUserIdAndEndedAtBetween(Long userId, LocalDateTime start, LocalDateTime end);

    List<FocusSession> findByStatusAndStartedAtBefore(com.nimvara.focus.model.FocusSessionStatus status, LocalDateTime cutoff);
}
