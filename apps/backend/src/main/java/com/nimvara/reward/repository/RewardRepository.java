package com.nimvara.reward.repository;

import com.nimvara.reward.model.Reward;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for {@link Reward} persistence operations.
 */
@Repository
public interface RewardRepository extends JpaRepository<Reward, Long> {

    java.util.List<Reward> findByActiveTrueOrderByPointsCostAsc();
}
