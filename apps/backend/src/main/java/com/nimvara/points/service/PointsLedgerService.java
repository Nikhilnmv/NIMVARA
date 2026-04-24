package com.nimvara.points.service;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.points.model.PointsEntryType;
import com.nimvara.points.model.PointsLedger;
import com.nimvara.points.model.PointsSourceType;
import com.nimvara.points.repository.PointsLedgerRepository;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PointsLedgerService {

    private final PointsLedgerRepository pointsLedgerRepository;
    private final UserRepository userRepository;

    @Transactional
    public PointsLedger awardPoints(Long userId,
                                    int points,
                                    PointsEntryType entryType,
                                    PointsSourceType sourceType,
                                    Long sourceId,
                                    String description) {
        if (points <= 0) {
            throw new IllegalArgumentException("Award points must be greater than zero");
        }
        UserEntity user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return recordEntry(user, points, entryType, sourceType, sourceId, description);
    }

    @Transactional
    public PointsLedger redeemPoints(UserEntity lockedUser,
                                     int pointsCost,
                                     PointsEntryType entryType,
                                     PointsSourceType sourceType,
                                     Long sourceId,
                                     String description) {
        if (pointsCost <= 0) {
            throw new IllegalArgumentException("Redemption points must be greater than zero");
        }
        return recordEntry(lockedUser, -pointsCost, entryType, sourceType, sourceId, description);
    }

    private PointsLedger recordEntry(UserEntity lockedUser,
                                     int deltaPoints,
                                     PointsEntryType entryType,
                                     PointsSourceType sourceType,
                                     Long sourceId,
                                     String description) {
        if (sourceId != null) {
            PointsLedger existing = pointsLedgerRepository.findBySourceTypeAndSourceId(sourceType, sourceId).orElse(null);
            if (existing != null) {
                synchronizeCachedBalance(lockedUser);
                return existing;
            }
        }

        PointsLedger ledger = pointsLedgerRepository.save(PointsLedger.builder()
                .userId(lockedUser.getId())
                .deltaPoints(deltaPoints)
                .entryType(entryType)
                .sourceType(sourceType)
                .sourceId(sourceId)
                .description(description)
                .build());

        synchronizeCachedBalance(lockedUser);
        return ledger;
    }

    private void synchronizeCachedBalance(UserEntity lockedUser) {
        Integer available = pointsLedgerRepository.sumDeltaPointsByUserId(lockedUser.getId());
        lockedUser.setPointsBalance(Math.max(0, available != null ? available : 0));
        userRepository.save(lockedUser);
    }
}
