package com.nimvara.focus;

import com.nimvara.courses.model.Course;
import com.nimvara.courses.model.CourseEnrollment;
import com.nimvara.courses.model.CourseEnrollmentStatus;
import com.nimvara.courses.repository.CourseEnrollmentRepository;
import com.nimvara.courses.repository.CourseRepository;
import com.nimvara.focus.dto.FocusTargetView;
import com.nimvara.focus.service.FocusTargetResolver;
import com.nimvara.workspace.model.WorkspaceModule;
import com.nimvara.workspace.repository.WorkspaceModuleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FocusTargetResolverTests {

    @Mock
    private WorkspaceModuleRepository workspaceModuleRepository;

    @Mock
    private CourseEnrollmentRepository courseEnrollmentRepository;

    @Mock
    private CourseRepository courseRepository;

    @InjectMocks
    private FocusTargetResolver focusTargetResolver;

    @Test
    void listWorkspaceTargetsForUserReturnsLaunchableModules() {
        when(workspaceModuleRepository.findByUserIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(
                WorkspaceModule.builder()
                        .id(11L)
                        .userId(7L)
                        .title("Algorithms")
                        .description("Practice space")
                        .build()
        ));

        List<FocusTargetView> targets = focusTargetResolver.listWorkspaceTargetsForUser(7L);

        assertEquals(1, targets.size());
        assertEquals(11L, targets.get(0).getTargetId());
        assertEquals("/boards/11", targets.get(0).getPath());
        assertEquals("Algorithms", targets.get(0).getTitle());
    }

    @Test
    void listCourseTargetsForUserFiltersDroppedEnrollments() {
        CourseEnrollment enrolled = CourseEnrollment.builder()
                .id(21L)
                .userId(7L)
                .courseId(100L)
                .status(CourseEnrollmentStatus.ENROLLED)
                .progressPercent(new BigDecimal("40.00"))
                .joinedAt(LocalDateTime.now().minusDays(2))
                .build();
        CourseEnrollment dropped = CourseEnrollment.builder()
                .id(22L)
                .userId(7L)
                .courseId(101L)
                .status(CourseEnrollmentStatus.DROPPED)
                .joinedAt(LocalDateTime.now().minusDays(5))
                .build();

        when(courseEnrollmentRepository.findByUserIdOrderByJoinedAtDesc(7L)).thenReturn(List.of(enrolled, dropped));
        when(courseRepository.findAllById(List.of(100L))).thenReturn(List.of(
                Course.builder()
                        .id(100L)
                        .title("Operating Systems")
                        .shortDescription("Processes, threads, and memory.")
                        .build()
        ));

        List<FocusTargetView> targets = focusTargetResolver.listCourseTargetsForUser(7L);

        assertEquals(1, targets.size());
        assertEquals(21L, targets.get(0).getTargetId());
        assertEquals("/courses/100", targets.get(0).getPath());
        assertEquals("Operating Systems", targets.get(0).getTitle());
    }
}
