package com.nimvara.challenges.repository;

import com.nimvara.challenges.model.ChallengeCompletion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChallengeCompletionRepository extends JpaRepository<ChallengeCompletion, Long> {

    List<ChallengeCompletion> findByUserIdOrderByCompletedAtDesc(Long userId);

    Optional<ChallengeCompletion> findByChallengeIdAndUserIdAndCompletionKey(Long challengeId, Long userId, String completionKey);

    boolean existsByChallengeIdAndUserIdAndCompletionKey(Long challengeId, Long userId, String completionKey);
}
