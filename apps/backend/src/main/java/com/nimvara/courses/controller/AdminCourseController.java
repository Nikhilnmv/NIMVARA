package com.nimvara.courses.controller;

import com.nimvara.courses.dto.AdminCourseDetailView;
import com.nimvara.courses.dto.AdminCourseListItem;
import com.nimvara.courses.dto.CourseForm;
import com.nimvara.courses.model.Course;
import com.nimvara.courses.model.CoursePublishStatus;
import com.nimvara.courses.service.CourseAdminService;
import com.nimvara.courses.service.CourseContentAdminService;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Admin-only controller for course management.
 *
 * <p>Follows the thin-controller pattern: all business logic
 * lives in {@link CourseAdminService}. This controller only
 * handles HTTP concerns (model binding, redirects, flash messages).</p>
 */
@Controller
@RequestMapping("/admin/courses")
@RequiredArgsConstructor
public class AdminCourseController {

    private final CourseAdminService courseAdminService;
    private final CourseContentAdminService courseContentAdminService;
    private final UserRepository userRepository;

    // ── List ─────────────────────────────────────────────────────────────

    @GetMapping
    public String listCourses(Model model) {
        List<AdminCourseListItem> courses = courseAdminService.listCoursesForAdmin();
        model.addAttribute("courses", courses);
        model.addAttribute("pageTitle", "Manage Courses");
        return "admin/courses/list";
    }

    // ── Create ───────────────────────────────────────────────────────────

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("courseForm", new CourseForm());
        model.addAttribute("statuses", CoursePublishStatus.values());
        model.addAttribute("pageTitle", "Create Course");
        return "admin/courses/new";
    }

    @PostMapping
    public String createCourse(@Valid @ModelAttribute("courseForm") CourseForm form,
                               BindingResult result,
                               Authentication auth,
                               Model model,
                               RedirectAttributes flash) {
        if (result.hasErrors()) {
            model.addAttribute("statuses", CoursePublishStatus.values());
            model.addAttribute("pageTitle", "Create Course");
            return "admin/courses/new";
        }

        Long adminId = getAdminId(auth);
        Course created = courseAdminService.createCourse(adminId, form);
        flash.addFlashAttribute("successMessage", "Course \"" + created.getTitle() + "\" created successfully.");
        return "redirect:/admin/courses/" + created.getId();
    }

    // ── Detail ───────────────────────────────────────────────────────────

    @GetMapping("/{id}")
    public String courseDetail(@PathVariable Long id, Model model) {
        AdminCourseDetailView detail = courseAdminService.getCourseDetail(id);
        com.nimvara.courses.dto.admin.content.ContentTreeViewModel tree = 
                courseContentAdminService.getCourseContentTree(id);

        model.addAttribute("course", detail);
        model.addAttribute("tree", tree);
        model.addAttribute("pageTitle", detail.getTitle());
        return "admin/courses/detail";
    }

    // ── Edit ─────────────────────────────────────────────────────────────

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable Long id, Model model) {
        CourseForm form = courseAdminService.getCourseFormForEdit(id);
        model.addAttribute("courseId", id);
        model.addAttribute("courseForm", form);
        model.addAttribute("statuses", CoursePublishStatus.values());
        model.addAttribute("pageTitle", "Edit Course");
        return "admin/courses/edit";
    }

    @PostMapping("/{id}")
    public String updateCourse(@PathVariable Long id,
                               @Valid @ModelAttribute("courseForm") CourseForm form,
                               BindingResult result,
                               Model model,
                               RedirectAttributes flash) {
        if (result.hasErrors()) {
            model.addAttribute("courseId", id);
            model.addAttribute("statuses", CoursePublishStatus.values());
            model.addAttribute("pageTitle", "Edit Course");
            return "admin/courses/edit";
        }

        Course updated = courseAdminService.updateCourse(id, form);
        flash.addFlashAttribute("successMessage", "Course \"" + updated.getTitle() + "\" updated successfully.");
        return "redirect:/admin/courses/" + id;
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private Long getAdminId(Authentication auth) {
        UserEntity user = userRepository.findByEmail(auth.getName()).orElseThrow();
        return user.getId();
    }
}
