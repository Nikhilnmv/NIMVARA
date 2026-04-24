package com.nimvara.focus.service;

import com.nimvara.courses.model.Course;
import com.nimvara.courses.model.CourseEnrollment;
import com.nimvara.courses.model.CourseEnrollmentStatus;
import com.nimvara.courses.repository.CourseEnrollmentRepository;
import com.nimvara.courses.repository.CourseRepository;
import com.nimvara.focus.dto.FocusTargetView;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.workspace.model.WorkspaceModule;
import com.nimvara.workspace.repository.WorkspaceModuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FocusTargetResolver {

    private final WorkspaceModuleRepository workspaceModuleRepository;
    private final CourseEnrollmentRepository courseEnrollmentRepository;
    private final CourseRepository courseRepository;

    public FocusTargetView resolve(FocusSession session) {
        if (session.getContextType() == FocusContextType.STANDALONE) {
            return FocusTargetView.builder()
                    .contextType(FocusContextType.STANDALONE)
                    .contextLabel("Standalone focus session")
                    .title("Independent Focus Session")
                    .subtitle("Continuous study monitoring that is not tied to a module.")
                    .path("/focus")
                    .build();
        }
        if (session.getContextType() == FocusContextType.WORKSPACE) {
            return resolveWorkspace(session.getWorkspaceModuleId());
        }
        if (session.getContextType() == FocusContextType.COURSE) {
            return resolveCourse(session.getCourseEnrollmentId());
        }
        return FocusTargetView.builder()
                .contextType(session.getContextType())
                .contextLabel("Focus target")
                .title("Unknown focus target")
                .subtitle("Target no longer exists")
                .path("/focus")
                .build();
    }

    public List<FocusTargetView> listWorkspaceTargetsForUser(Long userId) {
        return workspaceModuleRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(module -> FocusTargetView.builder()
                        .targetId(module.getId())
                        .contextType(FocusContextType.WORKSPACE)
                        .contextLabel("Workspace module")
                        .title(module.getTitle())
                        .subtitle(module.getDescription() != null && !module.getDescription().isBlank()
                                ? module.getDescription()
                                : "Personal workspace module")
                        .path("/boards/" + module.getId())
                        .build())
                .toList();
    }

    public List<FocusTargetView> listCourseTargetsForUser(Long userId) {
        List<CourseEnrollment> enrollments = courseEnrollmentRepository.findByUserIdOrderByJoinedAtDesc(userId).stream()
                .filter(enrollment -> enrollment.getStatus() == CourseEnrollmentStatus.ENROLLED)
                .toList();

        if (enrollments.isEmpty()) {
            return List.of();
        }

        Map<Long, Course> coursesById = courseRepository.findAllById(
                        enrollments.stream().map(CourseEnrollment::getCourseId).toList()
                ).stream()
                .collect(Collectors.toMap(Course::getId, Function.identity()));

        return enrollments.stream()
                .map(enrollment -> {
                    Course course = coursesById.get(enrollment.getCourseId());
                    String subtitle = course != null && course.getShortDescription() != null && !course.getShortDescription().isBlank()
                            ? course.getShortDescription()
                            : enrollmentSubtitle(enrollment);
                    return FocusTargetView.builder()
                            .targetId(enrollment.getId())
                            .contextType(FocusContextType.COURSE)
                            .contextLabel("Enrolled course")
                            .title(course != null ? course.getTitle() : "Course removed")
                            .subtitle(subtitle)
                            .path(course != null ? "/courses/" + course.getId() : "/courses")
                            .build();
                })
                .toList();
    }

    private FocusTargetView resolveWorkspace(Long moduleId) {
        WorkspaceModule module = moduleId == null ? null : workspaceModuleRepository.findById(moduleId).orElse(null);
        return FocusTargetView.builder()
                .targetId(moduleId)
                .contextType(FocusContextType.WORKSPACE)
                .contextLabel("Workspace module")
                .title(module != null ? module.getTitle() : "Workspace module removed")
                .subtitle(module != null && module.getDescription() != null && !module.getDescription().isBlank()
                        ? module.getDescription()
                        : "Personal workspace module")
                .path(moduleId != null ? "/boards/" + moduleId : "/boards")
                .build();
    }

    private FocusTargetView resolveCourse(Long enrollmentId) {
        CourseEnrollment enrollment = enrollmentId == null ? null : courseEnrollmentRepository.findById(enrollmentId).orElse(null);
        Course course = enrollment == null ? null : courseRepository.findById(enrollment.getCourseId()).orElse(null);
        Long courseId = enrollment != null ? enrollment.getCourseId() : null;
        return FocusTargetView.builder()
                .targetId(enrollmentId)
                .contextType(FocusContextType.COURSE)
                .contextLabel("Enrolled course")
                .title(course != null ? course.getTitle() : "Course removed")
                .subtitle(course != null && course.getShortDescription() != null && !course.getShortDescription().isBlank()
                        ? course.getShortDescription()
                        : "Student course context")
                .path(courseId != null ? "/courses/" + courseId : "/courses")
                .build();
    }

    private String enrollmentSubtitle(CourseEnrollment enrollment) {
        if (enrollment.getProgressPercent() != null && enrollment.getProgressPercent().compareTo(BigDecimal.ZERO) > 0) {
            return enrollment.getProgressPercent().stripTrailingZeros().toPlainString() + "% complete";
        }
        return "Continue your enrolled course";
    }
}
