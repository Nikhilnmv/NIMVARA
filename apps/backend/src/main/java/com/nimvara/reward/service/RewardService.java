package com.nimvara.reward.service;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.points.model.PointsEntryType;
import com.nimvara.points.model.PointsLedger;
import com.nimvara.points.model.PointsSourceType;
import com.nimvara.points.service.PointsLedgerService;
import com.nimvara.reward.dto.RewardRedemptionView;
import com.nimvara.reward.model.Reward;
import com.nimvara.reward.model.RewardRedemption;
import com.nimvara.reward.model.RedemptionStatus;
import com.nimvara.reward.repository.RewardRedemptionRepository;
import com.nimvara.reward.repository.RewardRepository;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service layer for reward and redemption operations.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RewardService {

    private final RewardRepository rewardRepository;
    private final RewardRedemptionRepository rewardRedemptionRepository;
    private final UserRepository userRepository;
    private final PointsService pointsService;
    private final PointsLedgerService pointsLedgerService;

    private static final String CODE_PREFIX = "NV-";
    private static final String CODE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * List all available rewards.
     */
    public List<Reward> listRewards() {
        return rewardRepository.findByActiveTrueOrderByPointsCostAsc();
    }

    /**
     * Get reward by ID.
     */
    public Reward getRewardById(Long rewardId) {
        return rewardRepository.findById(rewardId)
                .orElseThrow(() -> new ResourceNotFoundException("Reward not found"));
    }

    /**
     * Redeem a reward atomically with pessimistic locking.
     * Returns the redemption record with coupon code on success.
     * Throws exception if insufficient points.
     */
    @Transactional
    public RewardRedemption redeemReward(Long userId, Long rewardId) {
        // 1. Lock user row to prevent concurrent redemptions
        UserEntity user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // 2. Get reward
        Reward reward = getRewardById(rewardId);

        // 3. Compute available points
        int availablePoints = pointsService.getAvailablePoints(userId);

        // 4. Check if enough points
        if (availablePoints < reward.getPointsCost()) {
            log.warn("Insufficient points for user {}: has {}, needs {}", 
                     userId, availablePoints, reward.getPointsCost());
            throw new IllegalStateException(
                String.format("Insufficient points. You have %d points but need %d points.",
                             availablePoints, reward.getPointsCost()));
        }

        // 5. Generate coupon code
        String couponCode = (reward.getRewardCode() != null && !reward.getRewardCode().trim().isEmpty()) 
                                ? reward.getRewardCode() 
                                : generateCouponCode();

        // 6. Create SUCCESS redemption
        RewardRedemption redemption = RewardRedemption.builder()
                .userId(userId)
                .rewardId(rewardId)
                .status(RedemptionStatus.SUCCESS)
                .code(couponCode)
                .pointsCost(reward.getPointsCost())
                .build();

        RewardRedemption saved = rewardRedemptionRepository.save(redemption);

        PointsLedger ledgerEntry = pointsLedgerService.redeemPoints(
                user,
                reward.getPointsCost(),
                PointsEntryType.REWARD_REDEEMED,
                PointsSourceType.REWARD_REDEMPTION,
                saved.getId(),
                "Reward redemption: " + reward.getName()
        );

        saved.setPointsLedgerId(ledgerEntry.getId());
        saved = rewardRedemptionRepository.save(saved);
        
        log.info("Reward {} redeemed by user {} for {} points. Code: {}", 
                 rewardId, userId, reward.getPointsCost(), couponCode);

        return saved;
    }

    /**
     * Generate a unique coupon code in format NV-XXXX-XXXX.
     */
    public String generateCouponCode() {
        StringBuilder code = new StringBuilder(CODE_PREFIX);
        
        // Generate 4 characters
        for (int i = 0; i < 4; i++) {
            code.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        
        code.append("-");
        
        // Generate 4 more characters
        for (int i = 0; i < 4; i++) {
            code.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        
        return code.toString();
    }

    /**
     * Get recent redemptions for a user.
     */
    public List<RewardRedemption> getRecentRedemptions(Long userId) {
        return rewardRedemptionRepository.findTop5ByUserIdOrderByRedeemedAtDesc(userId);
    }

    public List<RewardRedemptionView> getRecentRedemptionViews(Long userId) {
        List<RewardRedemption> redemptions = rewardRedemptionRepository.findTop5ByUserIdOrderByRedeemedAtDesc(userId);
        Map<Long, String> rewardNames = rewardRepository.findAllById(redemptions.stream()
                        .map(RewardRedemption::getRewardId)
                        .toList())
                .stream()
                .collect(Collectors.toMap(Reward::getId, Reward::getName));

        return redemptions.stream()
                .map(redemption -> RewardRedemptionView.builder()
                        .id(redemption.getId())
                        .rewardId(redemption.getRewardId())
                        .rewardName(rewardNames.getOrDefault(redemption.getRewardId(), "Reward"))
                        .pointsCost(redemption.getPointsCost())
                        .redeemedAt(redemption.getRedeemedAt())
                        .status(redemption.getStatus())
                        .code(redemption.getCode())
                        .build())
                .toList();
    }
}
