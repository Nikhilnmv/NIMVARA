package com.nimvara.focus.repository;

import com.nimvara.focus.model.SessionEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SessionEventRepository extends JpaRepository<SessionEvent, Long> {

    List<SessionEvent> findByFocusSessionIdOrderByOccurredAtSecondAscIdAsc(Long focusSessionId);

    void deleteByFocusSessionId(Long focusSessionId);
}
