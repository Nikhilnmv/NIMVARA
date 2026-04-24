package com.nimvara.courses.controller;

import com.nimvara.courses.dto.student.StudentCourseDetailView;
import com.nimvara.courses.dto.student.StudentCourseListItem;
import com.nimvara.courses.model.CourseAssignment;
import com.nimvara.courses.model.CourseAssignmentSubmission;
import com.nimvara.courses.model.CourseContentItem;
import com.nimvara.courses.model.CourseEnrollment;
import com.nimvara.courses.service.CourseStudentService;
import com.nimvara.courses.service.StudentProgressService;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.model.UserRole;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.MalformedURLException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Student-facing controller for course browsing, enrollment, content access,
 * lesson progress, and assignment submission.
 *
 * <p>Follows the thin-controller pattern: business logic and access checks
 * live in {@link CourseStudentService} and {@link StudentProgressService}.</p>
 */
@Controller
@RequestMapping("/courses")
@RequiredArgsConstructor
@Slf4j
public class StudentCourseController {

    private final CourseStudentService courseStudentService;
    private final StudentProgressService progressService;
    private final UserRepository userRepository;

    @Value("${app.storage.location:uploads}")
    private String storageLocation;

    // ── Catalog ─────────────────────────────────────────────────────────

    @GetMapping
    public String courseCatalog(Authentication auth, Model model) {
        UserEntity user = resolveUser(auth);
        List<StudentCourseListItem> courses = courseStudentService.listPublishedCourses(user.getId());

        model.addAttribute("courses", courses);
        model.addAttribute("pageTitle", "Courses");
        return "courses/catalog";
    }

    // ── Course Detail ───────────────────────────────────────────────────

    @GetMapping("/{courseId}")
    public String courseDetail(@PathVariable Long courseId, Authentication auth, Model model) {
        UserEntity user = resolveUser(auth);
        StudentCourseDetailView detail = courseStudentService.getCourseDetail(courseId, user.getId());

        model.addAttribute("course", detail);
        model.addAttribute("pageTitle", detail.getTitle());
        return "courses/detail";
    }

    // ── Enrollment ──────────────────────────────────────────────────────

    @PostMapping("/{courseId}/enroll")
    public String enrollInCourse(@PathVariable Long courseId,
                                 Authentication auth,
                                 RedirectAttributes flash) {
        UserEntity user = resolveUser(auth);

        try {
            courseStudentService.enrollStudent(courseId, user.getId());
            flash.addFlashAttribute("successMessage", "Successfully enrolled! You can now access the course content.");
        } catch (IllegalStateException e) {
            flash.addFlashAttribute("infoMessage", "You are already enrolled in this course.");
        }

        return "redirect:/courses/" + courseId;
    }

    // ── Lesson Progress (Day 7) ─────────────────────────────────────────

    @PostMapping("/{courseId}/lessons/{lessonId}/toggle")
    public String toggleLessonProgress(@PathVariable Long courseId,
                                       @PathVariable Long lessonId,
                                       Authentication auth,
                                       RedirectAttributes flash) {
        UserEntity user = resolveUser(auth);

        try {
            progressService.toggleLessonComplete(courseId, lessonId, user.getId());
            flash.addFlashAttribute("successMessage", "Lesson progress updated.");
        } catch (SecurityException e) {
            flash.addFlashAttribute("errorMessage", "You must be enrolled to track progress.");
        }

        return "redirect:/courses/" + courseId;
    }

    // ── Assignment View & Submission (Day 7) ────────────────────────────

    @GetMapping("/{courseId}/assignments/{assignmentId}")
    public String viewAssignment(@PathVariable Long courseId,
                                 @PathVariable Long assignmentId,
                                 Authentication auth,
                                 Model model,
                                 RedirectAttributes flash) {
        UserEntity user = resolveUser(auth);

        if (user.getRole() != UserRole.ADMIN) {
            if (!courseStudentService.isEnrolled(courseId, user.getId())) {
                flash.addFlashAttribute("errorMessage", "You must be enrolled to view assignments.");
                return "redirect:/courses/" + courseId;
            }
        }

        CourseAssignment assignment = progressService.getAssignment(assignmentId);
        CourseEnrollment enrollment = progressService.getEnrollment(courseId, user.getId());
        CourseAssignmentSubmission submission = progressService.getSubmission(assignmentId, enrollment.getId());

        model.addAttribute("courseId", courseId);
        model.addAttribute("assignment", assignment);
        model.addAttribute("submission", submission);
        model.addAttribute("pageTitle", assignment.getTitle());
        return "courses/assignment";
    }

    @PostMapping("/{courseId}/assignments/{assignmentId}/submit")
    public String submitAssignment(@PathVariable Long courseId,
                                   @PathVariable Long assignmentId,
                                   @RequestParam("submissionText") String submissionText,
                                   Authentication auth,
                                   RedirectAttributes flash) {
        UserEntity user = resolveUser(auth);

        try {
            progressService.submitAssignment(courseId, assignmentId, user.getId(), submissionText);
            flash.addFlashAttribute("successMessage", "Assignment submitted successfully!");
        } catch (SecurityException e) {
            flash.addFlashAttribute("errorMessage", "You must be enrolled to submit assignments.");
        }

        return "redirect:/courses/" + courseId + "/assignments/" + assignmentId;
    }

    // ── Protected Content Viewer ────────────────────────────────────────

    @GetMapping("/{courseId}/content/{itemId}")
    public String viewContent(@PathVariable Long courseId,
                              @PathVariable Long itemId,
                              Authentication auth,
                              Model model,
                              RedirectAttributes flash) {
        UserEntity user = resolveUser(auth);

        // Admin can preview; students must be enrolled
        if (user.getRole() != UserRole.ADMIN) {
            if (!courseStudentService.isEnrolled(courseId, user.getId())) {
                flash.addFlashAttribute("errorMessage", "You must be enrolled to access this content.");
                return "redirect:/courses/" + courseId;
            }
        }

        CourseContentItem item = courseStudentService.getContentItem(itemId);

        model.addAttribute("courseId", courseId);
        model.addAttribute("item", item);
        model.addAttribute("pageTitle", item.getTitle());

        // Build the serving URL for files stored locally
        if (item.getStoragePath() != null) {
            model.addAttribute("fileUrl", "/uploads/" + item.getStoragePath());
        }

        return "courses/viewer";
    }

    // ── Protected File Download ─────────────────────────────────────────

    @GetMapping("/{courseId}/content/{itemId}/download")
    @ResponseBody
    public ResponseEntity<Resource> downloadContent(@PathVariable Long courseId,
                                                    @PathVariable Long itemId,
                                                    Authentication auth) {
        UserEntity user = resolveUser(auth);

        // Admin can download; students must be enrolled
        if (user.getRole() != UserRole.ADMIN) {
            courseStudentService.validateEnrolledAccess(courseId, user.getId());
        }

        CourseContentItem item = courseStudentService.getContentItem(itemId);

        if (item.getStoragePath() == null) {
            return ResponseEntity.notFound().build();
        }

        try {
            Path filePath = Paths.get(storageLocation).resolve(item.getStoragePath()).normalize();
            Resource resource = new UrlResource(filePath.toUri());

            if (!resource.exists() || !resource.isReadable()) {
                log.warn("[StudentCourse] File not found on disk: {}", filePath);
                return ResponseEntity.notFound().build();
            }

            String contentType = item.getMimeType() != null ? item.getMimeType() : "application/octet-stream";
            String filename = item.getOriginalFileName() != null ? item.getOriginalFileName() : "download";

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .body(resource);

        } catch (MalformedURLException e) {
            log.error("[StudentCourse] Malformed file URL for item {}", itemId, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    // ── Private helpers ─────────────────────────────────────────────────

    private UserEntity resolveUser(Authentication auth) {
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found: " + auth.getName()));
    }
}
