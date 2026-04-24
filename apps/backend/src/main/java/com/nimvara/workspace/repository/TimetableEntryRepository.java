package com.nimvara.workspace.repository;

import com.nimvara.workspace.model.TimetableEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TimetableEntryRepository extends JpaRepository<TimetableEntry, Long> {

    List<TimetableEntry> findByUserIdOrderByStartAtAsc(Long userId);

    List<TimetableEntry> findByUserIdAndStartAtBetweenOrderByStartAtAsc(Long userId, LocalDateTime start, LocalDateTime end);
}
