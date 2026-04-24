package com.nimvara.courses.repository;

import com.nimvara.courses.model.CourseAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CourseAssignmentRepository extends JpaRepository<CourseAssignment, Long> {

    List<CourseAssignment> findByCourseIdOrderByCreatedAtAsc(Long courseId);

    List<CourseAssignment> findByCourseLessonId(Long courseLessonId);

    long countByCourseId(Long courseId);
}
