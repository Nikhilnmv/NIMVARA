package com.nimvara.reward.repository;

import com.nimvara.reward.model.RewardRedemption;
import com.nimvara.reward.model.RedemptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for {@link RewardRedemption} persistence operations.
 */
@Repository
public interface RewardRedemptionRepository extends JpaRepository<RewardRedemption, Long> {

    List<RewardRedemption> findByUserId(Long userId);

    List<RewardRedemption> findTop5ByOrderByRedeemedAtDesc();

    List<RewardRedemption> findTop5ByUserIdOrderByRedeemedAtDesc(Long userId);

    long countByStatus(RedemptionStatus status);

    @Query("SELECT COALESCE(SUM(rr.pointsCost), 0) FROM RewardRedemption rr " +
           "WHERE rr.userId = :userId AND rr.status = 'SUCCESS'")
    Integer sumPointsCostByUserIdAndStatus(Long userId);
}
