package com.nimvara.dashboard;

import com.nimvara.dashboard.dto.DashboardView;
import com.nimvara.dashboard.controller.DashboardController;
import com.nimvara.dashboard.service.DashboardService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTests {

    @Mock
    private DashboardService dashboardService;

    @InjectMocks
    private DashboardController dashboardController;

    @Test
    void testDashboardRedirectsWhenUnauthenticated() {
        String view = dashboardController.dashboard(null, new ExtendedModelMap());
        assertEquals("redirect:/login", view);
    }

    @Test
    void testDashboardLoadsViewForAuthenticatedUser() {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken("student@nimvara.app", "n/a", List.of());
        DashboardView dashboardView = DashboardView.builder().studentName("Student").build();
        ExtendedModelMap model = new ExtendedModelMap();

        when(dashboardService.getDashboardData("student@nimvara.app")).thenReturn(dashboardView);

        String view = dashboardController.dashboard(authentication, model);

        assertEquals("dashboard", view);
        assertSame(dashboardView, model.get("dashboard"));
        assertEquals("Dashboard", model.get("pageTitle"));
    }

    @Test
    void testDashboardRedirectsAdminUsers() {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken("admin@nimvara.app", "n/a", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        String view = dashboardController.dashboard(authentication, new ExtendedModelMap());

        assertEquals("redirect:/admin", view);
    }
}
