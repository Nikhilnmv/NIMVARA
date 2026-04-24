package com.nimvara.focus;

import com.nimvara.focus.ai.FocusAiClient;
import com.nimvara.focus.ai.dto.FocusAiHealthResponse;
import com.nimvara.focus.dto.FocusAnalyticsSummaryView;
import com.nimvara.focus.model.EngagementState;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.FocusSessionStatus;
import com.nimvara.focus.service.FocusAnalyticsService;
import com.nimvara.focus.service.FocusSessionService;
import com.nimvara.focus.service.FocusTargetResolver;
import com.nimvara.storage.FileSystemStorageService;
import com.nimvara.focus.controller.FocusController;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ExtendedModelMap;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FocusControllerTests {

    @Mock
    private FocusSessionService focusSessionService;

    @Mock
    private FocusAnalyticsService focusAnalyticsService;

    @Mock
    private FocusTargetResolver focusTargetResolver;

    @Mock
    private UserRepository userRepository;
    @Mock
    private FileSystemStorageService fileSystemStorageService;
    @Mock
    private FocusAiClient focusAiClient;

    @InjectMocks
    private FocusController focusController;

    @Test
    void focusHubBuildsStandaloneLaunchView() {
        Authentication authentication = mock(Authentication.class);
        ExtendedModelMap model = new ExtendedModelMap();
        UserEntity user = UserEntity.builder().id(42L).email("student@nimvara.app").build();

        when(authentication.getName()).thenReturn("student@nimvara.app");
        when(userRepository.findByEmail("student@nimvara.app")).thenReturn(Optional.of(user));
        when(focusSessionService.getActiveSession(42L)).thenReturn(Optional.empty());
        when(focusAnalyticsService.getSummary(42L)).thenReturn(FocusAnalyticsSummaryView.builder()
                .totalFocusMinutes(0)
                .weeklyFocusMinutes(0)
                .averageSessionMinutes(0.0)
                .averageEngagementToday(0.0)
                .currentStreakDays(0L)
                .completedSessionCount(0)
                .dailyTotals(List.of())
                .build());
        when(focusAnalyticsService.getRecentHistory(42L, 5)).thenReturn(List.of());
        when(focusAiClient.isEnabled()).thenReturn(true);
        when(focusAiClient.getHealth()).thenReturn(new FocusAiHealthResponse(
                "running",
                "nimvara-ai-service",
                true,
                "AI tracking dependencies are available.",
                "3.11.9",
                List.of()
        ));

        String view = focusController.focusHub(authentication, model);

        assertEquals("focus/hub", view);
        assertEquals("Focus Hub", model.get("pageTitle"));
        assertEquals(true, ((com.nimvara.focus.dto.FocusAiAvailabilityView) model.get("aiAvailability")).isReady());
    }

    @Test
    void focusHubRedirectsToActiveWhenSessionExists() {
        Authentication authentication = mock(Authentication.class);
        UserEntity user = UserEntity.builder().id(42L).email("student@nimvara.app").build();

        when(authentication.getName()).thenReturn("student@nimvara.app");
        when(userRepository.findByEmail("student@nimvara.app")).thenReturn(Optional.of(user));
        when(focusSessionService.getActiveSession(42L)).thenReturn(Optional.of(FocusSession.builder()
                .id(99L)
                .userId(42L)
                .contextType(FocusContextType.WORKSPACE)
                .workspaceModuleId(10L)
                .startedAt(LocalDateTime.now().minusMinutes(5))
                .status(FocusSessionStatus.ACTIVE)
                .lastEngagementState(EngagementState.FOCUSED)
                .build()));

        String view = focusController.focusHub(authentication, new ExtendedModelMap());

        assertEquals("redirect:/focus/active", view);
    }

    @Test
    void updateEngagementUsesSafeReturnPath() {
        Authentication authentication = mock(Authentication.class);
        UserEntity user = UserEntity.builder().id(42L).email("student@nimvara.app").build();
        FocusSession session = FocusSession.builder()
                .id(99L)
                .userId(42L)
                .contextType(FocusContextType.WORKSPACE)
                .workspaceModuleId(10L)
                .status(FocusSessionStatus.ACTIVE)
                .lastEngagementState(EngagementState.TIRED)
                .startedAt(LocalDateTime.now().minusMinutes(10))
                .build();

        when(authentication.getName()).thenReturn("student@nimvara.app");
        when(userRepository.findByEmail("student@nimvara.app")).thenReturn(Optional.of(user));
        when(focusSessionService.setEngagement(42L, 99L, EngagementState.TIRED)).thenReturn(session);

        String safeView = focusController.updateEngagement(99L, EngagementState.TIRED, "/focus/active", authentication);
        String unsafeView = focusController.updateEngagement(99L, EngagementState.TIRED, "https://example.com", authentication);

        assertEquals("redirect:/focus/active", safeView);
        assertEquals("redirect:/boards/10", unsafeView);
    }
}
