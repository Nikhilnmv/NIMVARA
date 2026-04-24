package com.nimvara.focus.repository;

import com.nimvara.focus.model.SessionScreenshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SessionScreenshotRepository extends JpaRepository<SessionScreenshot, Long> {

    List<SessionScreenshot> findByFocusSessionIdOrderByOccurredAtSecondAscIdAsc(Long focusSessionId);

    java.util.Optional<SessionScreenshot> findByIdAndFocusSessionId(Long id, Long focusSessionId);

    void deleteByFocusSessionId(Long focusSessionId);
}
