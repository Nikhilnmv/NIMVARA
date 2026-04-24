package com.nimvara.courses;

import com.nimvara.courses.dto.admin.content.SectionForm;
import com.nimvara.courses.service.CourseAdminService;
import com.nimvara.courses.service.CourseContentAdminService;
import com.nimvara.courses.service.StudentProgressService;
import com.nimvara.courses.dto.AdminCourseDetailView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminCourseContentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CourseContentAdminService courseContentAdminService;

    @MockBean
    private CourseAdminService courseAdminService;

    @MockBean
    private StudentProgressService studentProgressService;

    // ── Security Tests ───────────────────────────────────────────────────

    @Test
    void testAnonymousCannotAccessNewSectionFlow() throws Exception {
        mockMvc.perform(get("/admin/courses/1/sections/new"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser(username = "alex@nimvara.com", roles = "STUDENT")
    void testStudentCannotAccessNewSectionFlow() throws Exception {
        mockMvc.perform(get("/admin/courses/1/sections/new"))
                .andExpect(status().isForbidden());
    }

    // ── Admin Content Flow ───────────────────────────────────────────────

    @Test
    @WithMockUser(username = "admin@nimvara.com", roles = "ADMIN")
    void testAdminCanLoadNewSectionForm() throws Exception {
        when(courseAdminService.getCourseDetail(1L)).thenReturn(
                AdminCourseDetailView.builder().id(1L).title("Test").build()
        );

        mockMvc.perform(get("/admin/courses/1/sections/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/courses/content/section_new"))
                .andExpect(model().attributeExists("sectionForm"));
    }

    @Test
    @WithMockUser(username = "admin@nimvara.com", roles = "ADMIN")
    void testAdminCanSubmitNewSection() throws Exception {
        mockMvc.perform(post("/admin/courses/1/sections")
                        .with(csrf())
                        .param("title", "Week 1: Fundamentals")
                        .param("description", "Intro content")
                        .param("sortOrder", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/courses/1"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(courseContentAdminService).createSection(eq(1L), any(SectionForm.class));
    }

    @Test
    @WithMockUser(username = "admin@nimvara.com", roles = "ADMIN")
    void testSectionValidationFailsOnBlankTitle() throws Exception {
        when(courseAdminService.getCourseDetail(1L)).thenReturn(
                AdminCourseDetailView.builder().id(1L).title("Test").build()
        );

        mockMvc.perform(post("/admin/courses/1/sections")
                        .with(csrf())
                        .param("title", "") // Title is required
                        .param("description", "Intro content"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/courses/content/section_new"))
                .andExpect(model().attributeHasFieldErrors("sectionForm", "title"));
    }
}
