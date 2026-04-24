package com.nimvara.challenges.repository;

import com.nimvara.challenges.model.Challenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ChallengeRepository extends JpaRepository<Challenge, Long> {

    List<Challenge> findByActiveTrueOrderByCreatedAtDesc();

    List<Challenge> findByActiveTrueAndStartsAtLessThanEqualAndEndsAtGreaterThanEqualOrderByCreatedAtDesc(
            LocalDateTime startsAt,
            LocalDateTime endsAt
    );
}
