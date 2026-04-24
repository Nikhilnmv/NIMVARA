package com.nimvara.focus;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.courses.model.CourseEnrollment;
import com.nimvara.courses.repository.CourseEnrollmentRepository;
import com.nimvara.focus.ai.FocusAiClient;
import com.nimvara.focus.ai.dto.FocusAiHealthResponse;
import com.nimvara.focus.ai.dto.FocusAiStartSessionResponse;
import com.nimvara.focus.ai.dto.FocusAiSummaryResponse;
import com.nimvara.focus.ai.dto.FocusAiTimelineResponse;
import com.nimvara.focus.dto.FocusTargetView;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusMonitorMode;
import com.nimvara.focus.model.EngagementState;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.FocusSessionStatus;
import com.nimvara.focus.repository.FocusSessionRepository;
import com.nimvara.focus.repository.SessionEventRepository;
import com.nimvara.focus.repository.SessionReportRepository;
import com.nimvara.focus.repository.SessionScreenshotRepository;
import com.nimvara.focus.service.FocusAiImportService;
import com.nimvara.focus.service.FocusSessionService;
import com.nimvara.focus.service.FocusTargetResolver;
import com.nimvara.points.service.PointsLedgerService;
import com.nimvara.focus.service.PointsPolicy;
import com.nimvara.workspace.model.WorkspaceModule;
import com.nimvara.workspace.repository.WorkspaceModuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class FocusSessionTests {

    @Mock
    private FocusSessionRepository focusSessionRepository;
    @Mock
    private SessionReportRepository sessionReportRepository;
    @Mock
    private SessionEventRepository sessionEventRepository;
    @Mock
    private SessionScreenshotRepository sessionScreenshotRepository;
    @Mock
    private WorkspaceModuleRepository workspaceModuleRepository;
    @Mock
    private CourseEnrollmentRepository courseEnrollmentRepository;
    @Mock
    private PointsPolicy pointsPolicy;
    @Mock
    private PointsLedgerService pointsLedgerService;
    @Mock
    private FocusTargetResolver focusTargetResolver;
    @Mock
    private FocusAiClient focusAiClient;
    @Mock
    private FocusAiImportService focusAiImportService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private FocusSessionService focusSessionService;

    private WorkspaceModule testModule;
    private FocusAiHealthResponse healthyAi;

    @BeforeEach
    void setUp() {
        testModule = WorkspaceModule.builder().id(1L).userId(100L).title("Test").build();
        healthyAi = new FocusAiHealthResponse("running", "nimvara-ai-service", true, "ready", "3.11.9", List.of());
    }

    @Test
    void testStartStandaloneSessionSuccess() {
        when(focusSessionRepository.findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(100L)).thenReturn(Optional.empty());
        when(focusAiClient.isEnabled()).thenReturn(true);
        when(focusAiClient.getHealth()).thenReturn(healthyAi);
        when(focusAiClient.startSession(100L, FocusContextType.STANDALONE, null, "Independent Focus Session", FocusMonitorMode.WINDOWED_SMALL))
                .thenReturn(new FocusAiStartSessionResponse("AI-STANDALONE", "started", "gui", "small"));
        when(focusSessionRepository.save(any(FocusSession.class))).thenAnswer(i -> {
            FocusSession session = i.getArgument(0);
            if (session.getId() == null) {
                session.setId(77L);
            }
            return session;
        });
        when(sessionEventRepository.save(any())).thenAnswer(i -> i.getArguments()[0]);

        FocusSession session = focusSessionService.startSession(100L, null, null, null);

        assertNotNull(session);
        assertEquals(FocusContextType.STANDALONE, session.getContextType());
        assertEquals("AI-STANDALONE", session.getAiSessionId());
        assertNull(session.getWorkspaceModuleId());
        assertNull(session.getCourseEnrollmentId());
    }

    @Test
    void testStartWorkspaceSessionSuccess() {
        when(workspaceModuleRepository.findById(1L)).thenReturn(Optional.of(testModule));
        when(focusSessionRepository.findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(100L)).thenReturn(Optional.empty());
        when(focusAiClient.isEnabled()).thenReturn(true);
        when(focusAiClient.getHealth()).thenReturn(healthyAi);
        when(focusAiClient.startSession(100L, FocusContextType.WORKSPACE, 1L, "Test", FocusMonitorMode.WINDOWED_SMALL))
                .thenReturn(new FocusAiStartSessionResponse("AI-123", "started", "gui", "small"));
        when(focusSessionRepository.save(any(FocusSession.class))).thenAnswer(i -> {
            FocusSession session = i.getArgument(0);
            if (session.getId() == null) {
                session.setId(99L);
            }
            return session;
        });
        when(sessionEventRepository.save(any())).thenAnswer(i -> i.getArguments()[0]);

        FocusSession session = focusSessionService.startSession(100L, FocusContextType.WORKSPACE, 1L, FocusMonitorMode.WINDOWED_SMALL);

        assertNotNull(session);
        assertEquals(FocusContextType.WORKSPACE, session.getContextType());
        assertEquals(1L, session.getWorkspaceModuleId());
        assertEquals(100L, session.getUserId());
        assertEquals("AI-123", session.getAiSessionId());
    }

    @Test
    void testStartSessionFailsForNullTarget() {
        assertThrows(IllegalArgumentException.class, () -> 
            focusSessionService.startSession(100L, FocusContextType.WORKSPACE, null, FocusMonitorMode.WINDOWED_SMALL)
        );
    }

    @Test
    void testStartSessionFailsForWrongOwner() {
        WorkspaceModule otherModule = WorkspaceModule.builder().id(2L).userId(999L).build();
        when(workspaceModuleRepository.findById(2L)).thenReturn(Optional.of(otherModule));

        assertThrows(ResourceNotFoundException.class, () -> 
            focusSessionService.startSession(100L, FocusContextType.WORKSPACE, 2L, FocusMonitorMode.WINDOWED_SMALL)
        );
    }

    @Test
    void testStartSessionFailsWhenAnotherSessionIsActive() {
        FocusSession existing = FocusSession.builder()
                .id(11L)
                .userId(100L)
                .contextType(FocusContextType.STANDALONE)
                .status(FocusSessionStatus.ACTIVE)
                .startedAt(LocalDateTime.now().minusMinutes(2))
                .build();
        when(focusSessionRepository.findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(100L)).thenReturn(Optional.of(existing));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> focusSessionService.startSession(100L, null, null, null));

        assertTrue(exception.getMessage().contains("already active"));
        verifyNoInteractions(focusAiClient);
    }

    @Test
    void testStartCourseSessionSuccess() {
        CourseEnrollment enrollment = CourseEnrollment.builder().id(10L).userId(100L).courseId(5L).build();
        when(courseEnrollmentRepository.findById(10L)).thenReturn(Optional.of(enrollment));
        when(focusSessionRepository.findFirstByUserIdAndEndedAtIsNullOrderByStartedAtDesc(100L)).thenReturn(Optional.empty());
        when(focusAiClient.isEnabled()).thenReturn(true);
        when(focusAiClient.getHealth()).thenReturn(healthyAi);
        when(focusTargetResolver.resolve(any(FocusSession.class))).thenReturn(FocusTargetView.builder().title("OS").build());
        when(focusAiClient.startSession(100L, FocusContextType.COURSE, 10L, "OS", FocusMonitorMode.WINDOWED_FULLSCREEN))
                .thenReturn(new FocusAiStartSessionResponse("AI-COURSE", "started", "gui", "fullscreen"));
        when(focusSessionRepository.save(any(FocusSession.class))).thenAnswer(i -> {
            FocusSession session = i.getArgument(0);
            if (session.getId() == null) {
                session.setId(10L);
            }
            return session;
        });
        when(sessionEventRepository.save(any())).thenAnswer(i -> i.getArguments()[0]);

        FocusSession session = focusSessionService.startSession(100L, FocusContextType.COURSE, 10L, FocusMonitorMode.WINDOWED_FULLSCREEN);

        assertNotNull(session);
        assertEquals(FocusContextType.COURSE, session.getContextType());
        assertEquals(10L, session.getCourseEnrollmentId());
    }

    @Test
    void testEndSessionImportsAiAnalytics() {
        FocusSession session = FocusSession.builder()
                .id(99L)
                .userId(100L)
                .aiSessionId("AI-123")
                .startedAt(LocalDateTime.now().minusMinutes(25))
                .lastEngagementState(EngagementState.NORMAL)
                .status(FocusSessionStatus.ACTIVE)
                .build();

        when(focusSessionRepository.findById(99L)).thenReturn(Optional.of(session));
        when(focusAiClient.isEnabled()).thenReturn(true);
        when(focusAiClient.stopSession("AI-123")).thenReturn(new FocusAiSummaryResponse(
                "AI-123",
                LocalDateTime.now().minusMinutes(25).toString(),
                LocalDateTime.now().toString(),
                1500,
                "25:00",
                1200,
                120,
                90,
                90,
                80,
                8,
                6,
                6,
                84,
                95,
                45,
                0,
                1,
                0,
                4,
                List.of(),
                List.of(),
                List.of(88.0, 90.0),
                List.of("NORMAL", "FOCUSED")
        ));
        when(focusAiClient.getTimeline("AI-123")).thenReturn(new FocusAiTimelineResponse(
                "AI-123",
                List.of("10:00:00", "10:05:00"),
                List.of(88.0, 92.0),
                List.of("NORMAL", "FOCUSED")
        ));
        when(focusAiImportService.importSessionAnalytics(any(), any(), any()))
                .thenReturn(new FocusAiImportService.ImportedFocusSessionData(
                        LocalDateTime.now().minusMinutes(25),
                        LocalDateTime.now(),
                        1500,
                        EngagementState.FOCUSED
                ));
        when(pointsPolicy.computePoints(anyInt(), any())).thenReturn(50);
        when(focusSessionRepository.save(any(FocusSession.class))).thenAnswer(i -> i.getArguments()[0]);

        FocusSession ended = focusSessionService.endSession(100L, 99L);

        assertEquals(FocusSessionStatus.COMPLETED, ended.getStatus());
        assertNotNull(ended.getEndedAt());
        assertTrue(ended.getDurationSeconds() > 0);
        assertEquals(50, ended.getPointsAwarded());

        verify(pointsLedgerService).awardPoints(eq(100L), eq(50), any(), any(), eq(99L), any());
        verify(eventPublisher).publishEvent(any());
    }

    @Test
    void testEndSessionMarksStopFailedWhenAiUnavailable() {
        FocusSession session = FocusSession.builder()
                .id(99L)
                .userId(100L)
                .aiSessionId("AI-123")
                .startedAt(LocalDateTime.now().minusMinutes(25))
                .lastEngagementState(EngagementState.NORMAL)
                .status(FocusSessionStatus.ACTIVE)
                .build();

        when(focusSessionRepository.findById(99L)).thenReturn(Optional.of(session));
        when(focusAiClient.isEnabled()).thenReturn(true);
        when(focusAiClient.stopSession("AI-123")).thenThrow(new RuntimeException("stop failed"));
        when(focusAiClient.getReport("AI-123")).thenThrow(new RuntimeException("report failed"));
        when(focusSessionRepository.save(any(FocusSession.class))).thenAnswer(i -> i.getArguments()[0]);

        assertThrows(IllegalStateException.class, () -> focusSessionService.endSession(100L, 99L));
        assertEquals(FocusSessionStatus.STOP_FAILED, session.getStatus());
    }

    @Test
    void testSetEngagementRecordsManualEvent() {
        FocusSession session = FocusSession.builder()
                .id(55L)
                .userId(100L)
                .startedAt(LocalDateTime.now().minusMinutes(10))
                .lastEngagementState(EngagementState.FOCUSED)
                .status(FocusSessionStatus.ACTIVE)
                .build();

        when(focusSessionRepository.findById(55L)).thenReturn(Optional.of(session));
        when(focusSessionRepository.save(any(FocusSession.class))).thenAnswer(i -> i.getArguments()[0]);
        when(sessionEventRepository.save(any())).thenAnswer(i -> i.getArguments()[0]);

        FocusSession updated = focusSessionService.setEngagement(100L, 55L, EngagementState.TIRED);

        assertEquals(EngagementState.TIRED, updated.getEngagementState());
        verify(sessionEventRepository).save(any());
    }

    @Test
    void testGetReportFailsForWrongOwner() {
        FocusSession session = FocusSession.builder()
                .id(88L)
                .userId(999L)
                .status(FocusSessionStatus.COMPLETED)
                .build();

        when(focusSessionRepository.findById(88L)).thenReturn(Optional.of(session));

        assertThrows(ResourceNotFoundException.class, () ->
                focusSessionService.getReportForSession(100L, 88L)
        );
    }
}
