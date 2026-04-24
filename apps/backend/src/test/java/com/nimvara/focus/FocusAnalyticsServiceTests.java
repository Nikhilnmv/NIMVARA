package com.nimvara.focus;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.focus.dto.FocusTargetView;
import com.nimvara.focus.model.EngagementState;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.FocusSessionStatus;
import com.nimvara.focus.model.SessionEvent;
import com.nimvara.focus.model.SessionEventType;
import com.nimvara.focus.model.SessionReport;
import com.nimvara.focus.model.SessionReportSource;
import com.nimvara.focus.repository.SessionScreenshotRepository;
import com.nimvara.focus.repository.FocusSessionRepository;
import com.nimvara.focus.repository.SessionEventRepository;
import com.nimvara.focus.repository.SessionReportRepository;
import com.nimvara.focus.service.FocusAnalyticsService;
import com.nimvara.focus.service.FocusTargetResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FocusAnalyticsServiceTests {

    @Mock
    private FocusSessionRepository focusSessionRepository;
    @Mock
    private SessionReportRepository sessionReportRepository;
    @Mock
    private SessionEventRepository sessionEventRepository;
    @Mock
    private SessionScreenshotRepository sessionScreenshotRepository;
    @Mock
    private FocusTargetResolver focusTargetResolver;

    @InjectMocks
    private FocusAnalyticsService focusAnalyticsService;

    @Test
    void testSummaryAggregatesFocusMetrics() {
        FocusSession session = FocusSession.builder()
                .id(1L)
                .userId(100L)
                .contextType(FocusContextType.WORKSPACE)
                .startedAt(LocalDateTime.now().minusHours(1))
                .endedAt(LocalDateTime.now().minusMinutes(15))
                .durationSeconds(45 * 60)
                .status(FocusSessionStatus.COMPLETED)
                .lastEngagementState(EngagementState.FOCUSED)
                .build();

        SessionReport report = SessionReport.builder()
                .focusSessionId(1L)
                .focusTimeSeconds(40 * 60)
                .averageEngagement(BigDecimal.valueOf(88))
                .summaryText("Manual summary")
                .reportSource(SessionReportSource.MANUAL)
                .build();

        when(focusSessionRepository.findByUserIdAndEndedAtIsNotNullOrderByEndedAtDesc(100L)).thenReturn(List.of(session));
        when(sessionReportRepository.findByFocusSessionIdIn(anyList())).thenReturn(List.of(report));

        var summary = focusAnalyticsService.getSummary(100L);

        assertEquals(40, summary.getTotalFocusMinutes());
        assertEquals(40, summary.getWeeklyFocusMinutes());
        assertEquals(45.0, summary.getAverageSessionMinutes());
        assertEquals(88.0, summary.getAverageEngagementToday());
        assertEquals(1, summary.getCompletedSessionCount());
    }

    @Test
    void testReportViewReturnsTimeline() {
        FocusSession session = FocusSession.builder()
                .id(9L)
                .userId(100L)
                .contextType(FocusContextType.WORKSPACE)
                .startedAt(LocalDateTime.now().minusMinutes(30))
                .endedAt(LocalDateTime.now())
                .durationSeconds(30 * 60)
                .status(FocusSessionStatus.COMPLETED)
                .pointsAwarded(24)
                .lastEngagementState(EngagementState.FOCUSED)
                .build();

        SessionReport report = SessionReport.builder()
                .focusSessionId(9L)
                .focusTimeSeconds(28 * 60)
                .distractionTimeSeconds(2 * 60)
                .averageEngagement(BigDecimal.valueOf(91))
                .summaryText("Manual backend summary")
                .reportSource(SessionReportSource.MANUAL)
                .build();

        SessionEvent event = SessionEvent.builder()
                .focusSessionId(9L)
                .eventType(SessionEventType.SESSION_COMPLETED)
                .occurredAtSecond(30 * 60)
                .timeLabel("30:00")
                .reason("Backend report generated")
                .engagementState(EngagementState.FOCUSED)
                .engagementScore(BigDecimal.valueOf(95))
                .build();

        when(focusSessionRepository.findById(9L)).thenReturn(Optional.of(session));
        when(sessionReportRepository.findByFocusSessionId(9L)).thenReturn(Optional.of(report));
        when(sessionEventRepository.findByFocusSessionIdOrderByOccurredAtSecondAscIdAsc(9L)).thenReturn(List.of(event));
        when(sessionScreenshotRepository.findByFocusSessionIdOrderByOccurredAtSecondAscIdAsc(9L)).thenReturn(List.of());
        when(focusTargetResolver.resolve(session)).thenReturn(FocusTargetView.builder()
                .title("Math Semester Board")
                .subtitle("Personal workspace module")
                .path("/boards/1")
                .build());

        var reportView = focusAnalyticsService.getReportView(100L, 9L);

        assertEquals("Math Semester Board", reportView.getTargetTitle());
        assertEquals(28, reportView.getFocusDurationMinutes());
        assertEquals(1, reportView.getTimeline().size());
    }

    @Test
    void testReportViewRejectsWrongOwner() {
        FocusSession session = FocusSession.builder()
                .id(9L)
                .userId(999L)
                .status(FocusSessionStatus.COMPLETED)
                .build();

        when(focusSessionRepository.findById(9L)).thenReturn(Optional.of(session));

        assertThrows(ResourceNotFoundException.class, () -> focusAnalyticsService.getReportView(100L, 9L));
    }
}
