package com.nimvara.focus.controller;

import com.nimvara.focus.ai.FocusAiClient;
import com.nimvara.focus.ai.dto.FocusAiHealthResponse;
import com.nimvara.focus.dto.FocusAiAvailabilityView;
import com.nimvara.focus.dto.FocusAnalyticsSummaryView;
import com.nimvara.focus.dto.FocusLiveSessionView;
import com.nimvara.focus.dto.FocusReportView;
import com.nimvara.focus.service.FocusAnalyticsService;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusMonitorMode;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.service.FocusSessionService;
import com.nimvara.focus.service.FocusTargetResolver;
import com.nimvara.storage.FileSystemStorageService;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

@Controller
@RequestMapping("/focus")
@RequiredArgsConstructor
public class FocusController {

    private final FocusSessionService focusService;
    private final FocusAnalyticsService focusAnalyticsService;
    private final FocusTargetResolver focusTargetResolver;
    private final UserRepository userRepository;
    private final FileSystemStorageService fileSystemStorageService;
    private final FocusAiClient focusAiClient;

    private Long getUserId(Authentication auth) {
        UserEntity user = userRepository.findByEmail(auth.getName()).orElseThrow();
        return user.getId();
    }

    @GetMapping
    public String focusHub(Authentication auth, Model model) {
        Long userId = getUserId(auth);
        
        Optional<FocusSession> activeSession = focusService.getActiveSession(userId);
        if (activeSession.isPresent()) {
            return "redirect:/focus/active";
        }

        FocusAnalyticsSummaryView analytics = focusAnalyticsService.getSummary(userId);
        FocusAiAvailabilityView aiAvailability = resolveAiAvailability();

        model.addAttribute("recentSessions", focusAnalyticsService.getRecentHistory(userId, 5));
        model.addAttribute("analytics", analytics);
        model.addAttribute("aiAvailability", aiAvailability);
        model.addAttribute("pageTitle", "Focus Hub");
        
        return "focus/hub";
    }

    @GetMapping("/active")
    public String activeSession(Authentication auth, Model model) {
        Long userId = getUserId(auth);
        
        Optional<FocusSession> activeSession = focusService.getActiveSession(userId);
        if (activeSession.isEmpty()) {
            return "redirect:/focus";
        }

        FocusSession session = activeSession.get();
        model.addAttribute("focusSession", session);
        model.addAttribute("target", focusTargetResolver.resolve(session));
        model.addAttribute("pageTitle", "Active Focus Session");
        
        return "focus/active";
    }

    @PostMapping("/start")
    public String startSession(@RequestParam(required = false) FocusContextType contextType,
                               @RequestParam(required = false) Long targetId,
                               Authentication auth,
                               RedirectAttributes redirectAttributes) {
        Long userId = getUserId(auth);
        
        try {
            focusService.startSession(userId, contextType, targetId, FocusMonitorMode.WINDOWED_SMALL);
            redirectAttributes.addFlashAttribute("sessionMessage", "Focus session started. The monitoring window should open automatically.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error starting session: " + e.getMessage());
            return "redirect:/focus";
        }
        
        return "redirect:/focus/active";
    }

    @PostMapping("/{sessionId}/stop")
    public String stopSession(@PathVariable Long sessionId,
                              Authentication auth,
                              RedirectAttributes redirectAttributes) {
        Long userId = getUserId(auth);
        try {
            FocusSession session = focusService.endSession(userId, sessionId);
            if (session.getStatus() == com.nimvara.focus.model.FocusSessionStatus.STOP_PENDING_IMPORT) {
                redirectAttributes.addFlashAttribute("errorMessage", "Session stopped, but AI analytics import is pending. Retry import from the report page.");
            }
            return "redirect:/focus/" + sessionId + "/report";
        } catch (Exception exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
            FocusSession current = focusService.getSessionForUser(userId, sessionId);
            if (current.getStatus() == com.nimvara.focus.model.FocusSessionStatus.STOP_PENDING_IMPORT
                    || current.getEndedAt() != null) {
                return "redirect:/focus/" + sessionId + "/report";
            }
            return "redirect:/focus/active";
        }
    }

    @PostMapping("/{sessionId}/retry-import")
    public String retryImport(@PathVariable Long sessionId,
                              Authentication auth,
                              RedirectAttributes redirectAttributes) {
        Long userId = getUserId(auth);
        try {
            focusService.retryImport(userId, sessionId);
            redirectAttributes.addFlashAttribute("successMessage", "AI analytics import completed.");
        } catch (Exception exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/focus/" + sessionId + "/report";
    }

    @GetMapping("/{sessionId}/report")
    public String sessionReport(@PathVariable Long sessionId,
                                Authentication auth,
                                Model model) {
        Long userId = getUserId(auth);
        FocusReportView reportView = focusAnalyticsService.getReportView(userId, sessionId);
        model.addAttribute("reportView", reportView);
        model.addAttribute("pageTitle", "Session Report");

        return "focus/report";
    }

    @GetMapping("/history")
    public String sessionHistory(Authentication auth, Model model, RedirectAttributes redirectAttributes) {
        try {
            Long userId = getUserId(auth);
            model.addAttribute("analytics", focusAnalyticsService.getSummary(userId));
            model.addAttribute("sessions", focusAnalyticsService.getHistory(userId));
            model.addAttribute("pageTitle", "Focus History");
            return "focus/history";
        } catch (Exception e) {
            e.printStackTrace();
            model.addAttribute("error", "Exception in history: " + e.getMessage() + " | " + e.getClass().getName());
            return "error/500";
        }
    }

    @GetMapping("/{sessionId}/live")
    @ResponseBody
    public FocusLiveSessionView liveSession(@PathVariable Long sessionId, Authentication auth) {
        Long userId = getUserId(auth);
        return focusService.getLiveSessionView(userId, sessionId);
    }

    @PostMapping("/{sessionId}/monitor-mode")
    public String updateMonitorMode(@PathVariable Long sessionId,
                                    @RequestParam FocusMonitorMode monitorMode,
                                    Authentication auth,
                                    RedirectAttributes redirectAttributes) {
        Long userId = getUserId(auth);
        try {
            FocusMonitorMode applied = focusService.updateMonitorMode(userId, sessionId, monitorMode);
            redirectAttributes.addFlashAttribute("successMessage", "Monitor window updated to " + formatMonitorMode(applied) + ".");
        } catch (Exception exception) {
            redirectAttributes.addFlashAttribute("errorMessage", "Unable to update monitor window: " + exception.getMessage());
        }
        return "redirect:/focus/active";
    }

    @GetMapping("/{sessionId}/screenshots/{screenshotId}")
    public ResponseEntity<Resource> screenshot(@PathVariable Long sessionId,
                                               @PathVariable Long screenshotId,
                                               Authentication auth) {
        Long userId = getUserId(auth);
        var screenshot = focusService.getScreenshotForSession(userId, sessionId, screenshotId);
        Resource resource = fileSystemStorageService.loadAsResource(screenshot.getImagePath());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(resource);
    }

    @PostMapping("/{sessionId}/engagement")
    public String updateEngagement(@PathVariable Long sessionId,
                                   @RequestParam com.nimvara.focus.model.EngagementState engagementState,
                                   @RequestParam(required = false) String returnTo,
                                   Authentication auth) {
        Long userId = getUserId(auth);
        FocusSession session = focusService.setEngagement(userId, sessionId, engagementState);
        String fallback = session.getContextType() == FocusContextType.WORKSPACE && session.getWorkspaceModuleId() != null
                ? "/boards/" + session.getWorkspaceModuleId()
                : "/focus/active";
        return "redirect:" + sanitizeReturnPath(returnTo, fallback);
    }

    private String sanitizeReturnPath(String returnTo, String fallback) {
        if (!StringUtils.hasText(returnTo)) {
            return fallback;
        }
        if (!returnTo.startsWith("/") || returnTo.startsWith("//")) {
            return fallback;
        }
        return returnTo;
    }

    private FocusAiAvailabilityView resolveAiAvailability() {
        if (!focusAiClient.isEnabled()) {
            return FocusAiAvailabilityView.builder()
                    .enabled(false)
                    .reachable(false)
                    .ready(false)
                    .status("disabled")
                    .message("AI tracking is disabled by configuration. Focus sessions will use manual fallback only when supported.")
                    .missingDependencies(java.util.List.of())
                    .build();
        }

        try {
            FocusAiHealthResponse health = focusAiClient.getHealth();
            return FocusAiAvailabilityView.builder()
                    .enabled(true)
                    .reachable(true)
                    .ready(health.ready())
                    .status(health.status())
                    .message(health.message())
                    .pythonVersion(health.pythonVersion())
                    .missingDependencies(health.missingDependencies() == null ? java.util.List.of() : health.missingDependencies())
                    .build();
        } catch (RuntimeException exception) {
            return FocusAiAvailabilityView.builder()
                    .enabled(true)
                    .reachable(false)
                    .ready(false)
                    .status("offline")
                    .message(exception.getMessage())
                    .missingDependencies(java.util.List.of())
                    .build();
        }
    }

    private String formatMonitorMode(FocusMonitorMode monitorMode) {
        return switch (monitorMode) {
            case WINDOWED_SMALL -> "small window";
            case WINDOWED_FULLSCREEN -> "full screen";
            case HIDDEN -> "hidden mode";
        };
    }
}
