package com.nimvara.courses.repository;

import com.nimvara.courses.model.CourseLesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CourseLessonRepository extends JpaRepository<CourseLesson, Long> {

    List<CourseLesson> findByCourseSectionIdOrderBySortOrderAsc(Long courseSectionId);
}
