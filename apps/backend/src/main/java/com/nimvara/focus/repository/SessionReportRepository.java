package com.nimvara.focus.repository;

import com.nimvara.focus.model.SessionReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SessionReportRepository extends JpaRepository<SessionReport, Long> {

    Optional<SessionReport> findByFocusSessionId(Long focusSessionId);

    List<SessionReport> findByFocusSessionIdIn(Collection<Long> focusSessionIds);
}
