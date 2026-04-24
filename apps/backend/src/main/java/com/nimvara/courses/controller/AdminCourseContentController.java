package com.nimvara.courses.controller;

import com.nimvara.courses.dto.admin.content.AssignmentForm;
import com.nimvara.courses.dto.admin.content.LessonForm;
import com.nimvara.courses.dto.admin.content.MaterialUploadForm;
import com.nimvara.courses.dto.admin.content.SectionForm;
import com.nimvara.courses.service.CourseAdminService;
import com.nimvara.courses.service.CourseContentAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/courses/{courseId}")
@RequiredArgsConstructor
public class AdminCourseContentController {

    private final CourseContentAdminService courseContentAdminService;
    private final CourseAdminService courseAdminService;

    // ── Sections ──────────────────────────────────────────────────────────

    @GetMapping("/sections/new")
    public String showCreateSectionForm(@PathVariable Long courseId, Model model) {
        model.addAttribute("course", courseAdminService.getCourseDetail(courseId));
        model.addAttribute("sectionForm", new SectionForm());
        model.addAttribute("pageTitle", "Create Section");
        return "admin/courses/content/section_new";
    }

    @PostMapping("/sections")
    public String createSection(@PathVariable Long courseId,
                                @Valid @ModelAttribute("sectionForm") SectionForm form,
                                BindingResult result,
                                Model model,
                                RedirectAttributes flash) {
        if (result.hasErrors()) {
            model.addAttribute("course", courseAdminService.getCourseDetail(courseId));
            model.addAttribute("pageTitle", "Create Section");
            return "admin/courses/content/section_new";
        }
        courseContentAdminService.createSection(courseId, form);
        flash.addFlashAttribute("successMessage", "Section '" + form.getTitle() + "' created.");
        return "redirect:/admin/courses/" + courseId;
    }

    // ── Lessons ──────────────────────────────────────────────────────────

    @GetMapping("/sections/{sectionId}/lessons/new")
    public String showCreateLessonForm(@PathVariable Long courseId,
                                       @PathVariable Long sectionId,
                                       Model model) {
        model.addAttribute("course", courseAdminService.getCourseDetail(courseId));
        model.addAttribute("sectionId", sectionId);
        model.addAttribute("lessonForm", new LessonForm());
        model.addAttribute("pageTitle", "Create Lesson");
        return "admin/courses/content/lesson_new";
    }

    @PostMapping("/sections/{sectionId}/lessons")
    public String createLesson(@PathVariable Long courseId,
                               @PathVariable Long sectionId,
                               @Valid @ModelAttribute("lessonForm") LessonForm form,
                               BindingResult result,
                               Model model,
                               RedirectAttributes flash) {
        if (result.hasErrors()) {
            model.addAttribute("course", courseAdminService.getCourseDetail(courseId));
            model.addAttribute("sectionId", sectionId);
            model.addAttribute("pageTitle", "Create Lesson");
            return "admin/courses/content/lesson_new";
        }
        courseContentAdminService.createLesson(courseId, sectionId, form);
        flash.addFlashAttribute("successMessage", "Lesson '" + form.getTitle() + "' created.");
        return "redirect:/admin/courses/" + courseId;
    }

    // ── Materials ────────────────────────────────────────────────────────

    @GetMapping("/lessons/{lessonId}/materials/new")
    public String showUploadMaterialForm(@PathVariable Long courseId,
                                         @PathVariable Long lessonId,
                                         Model model) {
        model.addAttribute("course", courseAdminService.getCourseDetail(courseId));
        model.addAttribute("lessonId", lessonId);
        model.addAttribute("materialUploadForm", new MaterialUploadForm());
        model.addAttribute("pageTitle", "Upload Material");
        return "admin/courses/content/material_new";
    }

    @PostMapping("/lessons/{lessonId}/materials")
    public String uploadMaterial(@PathVariable Long courseId,
                                 @PathVariable Long lessonId,
                                 @Valid @ModelAttribute("materialUploadForm") MaterialUploadForm form,
                                 BindingResult result,
                                 Model model,
                                 RedirectAttributes flash) {
        if (result.hasErrors()) {
            model.addAttribute("course", courseAdminService.getCourseDetail(courseId));
            model.addAttribute("lessonId", lessonId);
            model.addAttribute("pageTitle", "Upload Material");
            return "admin/courses/content/material_new";
        }
        try {
            courseContentAdminService.addMaterial(courseId, lessonId, form);
            flash.addFlashAttribute("successMessage", "Material '" + form.getTitle() + "' uploaded successfully.");
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("errorMessage", e.getMessage());
        } catch (RuntimeException e) {
            flash.addFlashAttribute("errorMessage", "Failed to upload file. Please try again.");
        }
        return "redirect:/admin/courses/" + courseId;
    }

    // ── Assignments ──────────────────────────────────────────────────────

    @GetMapping("/lessons/{lessonId}/assignments/new")
    public String showCreateAssignmentForm(@PathVariable Long courseId,
                                           @PathVariable Long lessonId,
                                           Model model) {
        model.addAttribute("course", courseAdminService.getCourseDetail(courseId));
        model.addAttribute("lessonId", lessonId);
        model.addAttribute("assignmentForm", new AssignmentForm());
        model.addAttribute("pageTitle", "Create Assignment");
        return "admin/courses/content/assignment_new";
    }

    @PostMapping("/lessons/{lessonId}/assignments")
    public String createAssignment(@PathVariable Long courseId,
                                   @PathVariable Long lessonId,
                                   @Valid @ModelAttribute("assignmentForm") AssignmentForm form,
                                   BindingResult result,
                                   Model model,
                                   RedirectAttributes flash) {
        if (result.hasErrors()) {
            model.addAttribute("course", courseAdminService.getCourseDetail(courseId));
            model.addAttribute("lessonId", lessonId);
            model.addAttribute("pageTitle", "Create Assignment");
            return "admin/courses/content/assignment_new";
        }
        courseContentAdminService.createAssignment(courseId, lessonId, form);
        flash.addFlashAttribute("successMessage", "Assignment '" + form.getTitle() + "' created.");
        return "redirect:/admin/courses/" + courseId;
    }
}
