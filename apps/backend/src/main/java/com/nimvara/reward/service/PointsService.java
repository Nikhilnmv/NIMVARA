package com.nimvara.reward.service;

import com.nimvara.points.dto.PointsActivityView;
import com.nimvara.points.model.PointsLedger;
import com.nimvara.points.repository.PointsLedgerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Single source of truth for points calculations.
 * Computes balances from the persisted points ledger.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointsService {

    private final PointsLedgerRepository pointsLedgerRepository;

    /**
     * Get total points earned from all positive ledger entries.
     */
    public int getTotalEarnedPoints(Long userId) {
        Integer earned = pointsLedgerRepository.sumPositiveDeltaPointsByUserId(userId);
        return earned != null ? earned : 0;
    }

    /**
     * Get total points spent from negative ledger entries.
     */
    public int getTotalSpentPoints(Long userId) {
        Integer spent = pointsLedgerRepository.sumNegativeDeltaPointsByUserId(userId);
        return spent != null ? Math.abs(spent) : 0;
    }

    /**
     * Get available points (earned - spent).
     * This is the single source of truth for user's point balance.
     */
    public int getAvailablePoints(Long userId) {
        Integer available = pointsLedgerRepository.sumDeltaPointsByUserId(userId);
        
        log.debug("Points for user {}: earned={}, spent={}, available={}", 
                  userId, getTotalEarnedPoints(userId), getTotalSpentPoints(userId), available);
        
        return Math.max(0, available != null ? available : 0); // Never negative
    }

    public List<PointsActivityView> getRecentActivity(Long userId) {
        return pointsLedgerRepository.findTop10ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toActivityView)
                .toList();
    }

    private PointsActivityView toActivityView(PointsLedger ledger) {
        return PointsActivityView.builder()
                .id(ledger.getId())
                .deltaPoints(ledger.getDeltaPoints())
                .entryType(ledger.getEntryType())
                .description(ledger.getDescription())
                .createdAt(ledger.getCreatedAt())
                .build();
    }
}
