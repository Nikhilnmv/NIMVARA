package com.nimvara.gamification;

import com.nimvara.challenges.model.Challenge;
import com.nimvara.challenges.model.ChallengeCompletion;
import com.nimvara.challenges.model.ChallengeType;
import com.nimvara.challenges.repository.ChallengeCompletionRepository;
import com.nimvara.challenges.repository.ChallengeRepository;
import com.nimvara.challenges.service.ChallengeEvaluationService;
import com.nimvara.focus.event.FocusSessionCompletedEvent;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.FocusSessionStatus;
import com.nimvara.focus.model.SessionReport;
import com.nimvara.focus.model.SessionReportSource;
import com.nimvara.focus.repository.FocusSessionRepository;
import com.nimvara.focus.repository.SessionReportRepository;
import com.nimvara.focus.service.FocusSessionService;
import com.nimvara.points.model.PointsLedger;
import com.nimvara.points.repository.PointsLedgerRepository;
import com.nimvara.reward.model.Reward;
import com.nimvara.reward.repository.RewardRepository;
import com.nimvara.reward.service.PointsService;
import com.nimvara.reward.service.RewardService;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class Day12GamificationIntegrationTest {

    @Autowired
    private RewardService rewardService;

    @Autowired
    private PointsService pointsService;

    @Autowired
    private ChallengeEvaluationService challengeEvaluationService;

    @Autowired
    private FocusSessionService focusSessionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ChallengeRepository challengeRepository;

    @Autowired
    private ChallengeCompletionRepository challengeCompletionRepository;

    @Autowired
    private PointsLedgerRepository pointsLedgerRepository;

    @Autowired
    private RewardRepository rewardRepository;

    @Autowired
    private FocusSessionRepository focusSessionRepository;

    @Autowired
    private SessionReportRepository sessionReportRepository;

    private UserEntity testUser;

    @BeforeEach
    void setUp() {
        testUser = userRepository.save(UserEntity.builder()
                .name("Gamification Test User")
                .email("test-gamification" + System.currentTimeMillis() + "@example.com")
                .passwordHash("hash")
                .role(com.nimvara.user.model.UserRole.STUDENT)
                .build());
    }

    @Test
    void testInsufficientBalanceRedemptionRejection() {
        // User has 0 points initially
        Reward reward = rewardRepository.save(Reward.builder()
                .name("Expensive Reward")
                .pointsCost(500)
                .build());

        assertThatThrownBy(() -> rewardService.redeemReward(testUser.getId(), reward.getId()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient points");
    }

    @Test
    void testSuccessfulRedemptionAndPointsSync() {
        // Award 1000 points manually
        pointsLedgerRepository.save(PointsLedger.builder()
                .userId(testUser.getId())
                .deltaPoints(1000)
                .entryType(com.nimvara.points.model.PointsEntryType.ADMIN_ADJUSTMENT)
                .sourceType(com.nimvara.points.model.PointsSourceType.ADMIN)
                .build());
        
        testUser.setPointsBalance(1000); // Sync
        userRepository.save(testUser);

        Reward reward = rewardRepository.save(Reward.builder()
                .name("Sticker")
                .pointsCost(150)
                .build());

        // Redeem
        var redemption = rewardService.redeemReward(testUser.getId(), reward.getId());
        
        assertThat(redemption).isNotNull();
        assertThat(redemption.getCode()).isNotBlank();
        
        // Assert point calculations
        assertThat(pointsService.getAvailablePoints(testUser.getId())).isEqualTo(850);
        assertThat(pointsService.getTotalSpentPoints(testUser.getId())).isEqualTo(150);

        UserEntity updatedUser = userRepository.findById(testUser.getId()).get();
        assertThat(updatedUser.getPointsBalance()).isEqualTo(850);
        
        // Assert ledger entry
        List<PointsLedger> ledger = pointsLedgerRepository.findAll();
        assertThat(ledger).anyMatch(l -> l.getDeltaPoints() == -150 && l.getSourceId().equals(redemption.getId()));
    }

    @Test
    void testChallengeEvaluationAndIdempotencyOnFocusCompletion() {
        // Setup challenge: SESSIONS_COUNT target 2
        Challenge challenge = challengeRepository.save(Challenge.builder()
                .title("2 Sessions Master")
                .challengeType(ChallengeType.SESSIONS_COUNT)
                .targetValue(2)
                .pointsReward(300)
                .ruleParameters("{\"targetSessions\": 2, \"windowDays\": 1}")
                .repeatable(false)
                .build());

        createCompletedSessionWithReport(0, 25, 20, 82);

        // Evaluation shouldn't complete it
        challengeEvaluationService.handleFocusSessionCompleted(new FocusSessionCompletedEvent(this, 1L, testUser.getId()));
        
        assertThat(challengeCompletionRepository.findByUserIdOrderByCompletedAtDesc(testUser.getId())).isEmpty();

        createCompletedSessionWithReport(0, 35, 28, 90);

        // Evaluation MUST complete it now
        challengeEvaluationService.handleFocusSessionCompleted(new FocusSessionCompletedEvent(this, 2L, testUser.getId()));

        List<ChallengeCompletion> completions = challengeCompletionRepository.findByUserIdOrderByCompletedAtDesc(testUser.getId());
        assertThat(completions).hasSize(1);
        assertThat(completions.get(0).getCompletionKey()).isEqualTo("ONE_TIME");

        // Points should be awarded
        assertThat(pointsService.getAvailablePoints(testUser.getId())).isEqualTo(300);

        // Test idempotency: send event again, should not create dupes
        challengeEvaluationService.handleFocusSessionCompleted(new FocusSessionCompletedEvent(this, 3L, testUser.getId()));
        assertThat(challengeCompletionRepository.findByUserIdOrderByCompletedAtDesc(testUser.getId())).hasSize(1);
        assertThat(pointsService.getAvailablePoints(testUser.getId())).isEqualTo(300);
    }

    @Test
    void testConsecutiveDaysChallengeUsesFocusLogs() {
        Challenge challenge = challengeRepository.save(Challenge.builder()
                .title("Three Day Streak")
                .challengeType(ChallengeType.CONSECUTIVE_DAYS)
                .targetValue(3)
                .pointsReward(180)
                .ruleParameters("{\"targetDays\": 3, \"minMinutesPerDay\": 20, \"windowDays\": 7}")
                .repeatable(false)
                .build());

        createCompletedSessionWithReport(2, 30, 30, 88);
        createCompletedSessionWithReport(1, 40, 40, 91);
        FocusSession today = createCompletedSessionWithReport(0, 25, 25, 85);

        challengeEvaluationService.handleFocusSessionCompleted(new FocusSessionCompletedEvent(this, today.getId(), testUser.getId()));

        List<ChallengeCompletion> completions = challengeCompletionRepository.findByUserIdOrderByCompletedAtDesc(testUser.getId());
        assertThat(completions).hasSize(1);
        assertThat(completions.get(0).getChallengeId()).isEqualTo(challenge.getId());
        assertThat(pointsService.getAvailablePoints(testUser.getId())).isEqualTo(180);
    }

    @Test
    void testEngagementThresholdChallengeUsesSessionReports() {
        Challenge challenge = challengeRepository.save(Challenge.builder()
                .title("High Engagement")
                .challengeType(ChallengeType.ENGAGEMENT_THRESHOLD)
                .targetValue(80)
                .pointsReward(220)
                .ruleParameters("{\"minAverageEngagement\": 80, \"minSessions\": 2, \"windowDays\": 7}")
                .repeatable(false)
                .build());

        createCompletedSessionWithReport(1, 35, 35, 84);
        FocusSession latest = createCompletedSessionWithReport(0, 40, 38, 86);

        challengeEvaluationService.handleFocusSessionCompleted(new FocusSessionCompletedEvent(this, latest.getId(), testUser.getId()));

        List<ChallengeCompletion> completions = challengeCompletionRepository.findByUserIdOrderByCompletedAtDesc(testUser.getId());
        assertThat(completions).hasSize(1);
        assertThat(completions.get(0).getChallengeId()).isEqualTo(challenge.getId());
        assertThat(pointsService.getAvailablePoints(testUser.getId())).isEqualTo(220);
    }

    private FocusSession createCompletedSessionWithReport(int daysAgo, int durationMinutes, int focusMinutes, int averageEngagement) {
        LocalDateTime endTime = LocalDateTime.now().minusDays(daysAgo);
        FocusSession session = focusSessionRepository.save(FocusSession.builder()
                .userId(testUser.getId())
                .contextType(FocusContextType.WORKSPACE)
                .startedAt(endTime.minusMinutes(durationMinutes))
                .endedAt(endTime)
                .durationSeconds(durationMinutes * 60)
                .status(FocusSessionStatus.COMPLETED)
                .build());

        sessionReportRepository.save(SessionReport.builder()
                .focusSessionId(session.getId())
                .focusTimeSeconds(focusMinutes * 60)
                .averageEngagement(BigDecimal.valueOf(averageEngagement))
                .reportSource(SessionReportSource.MANUAL)
                .summaryText("Test report")
                .build());
        return session;
    }
}
