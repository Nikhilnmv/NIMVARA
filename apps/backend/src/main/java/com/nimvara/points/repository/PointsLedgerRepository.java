package com.nimvara.points.repository;

import com.nimvara.points.model.PointsLedger;
import com.nimvara.points.model.PointsSourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PointsLedgerRepository extends JpaRepository<PointsLedger, Long> {

    List<PointsLedger> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsBySourceTypeAndSourceId(PointsSourceType sourceType, Long sourceId);

    Optional<PointsLedger> findBySourceTypeAndSourceId(PointsSourceType sourceType, Long sourceId);

    @Query("SELECT COALESCE(SUM(p.deltaPoints), 0) FROM PointsLedger p WHERE p.userId = :userId")
    Integer sumDeltaPointsByUserId(Long userId);

    @Query("SELECT COALESCE(SUM(CASE WHEN p.deltaPoints > 0 THEN p.deltaPoints ELSE 0 END), 0) FROM PointsLedger p WHERE p.userId = :userId")
    Integer sumPositiveDeltaPointsByUserId(Long userId);

    @Query("SELECT COALESCE(SUM(CASE WHEN p.deltaPoints < 0 THEN p.deltaPoints ELSE 0 END), 0) FROM PointsLedger p WHERE p.userId = :userId")
    Integer sumNegativeDeltaPointsByUserId(Long userId);
}
