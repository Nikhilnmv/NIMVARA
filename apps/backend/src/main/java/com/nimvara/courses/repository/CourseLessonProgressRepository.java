package com.nimvara.courses.repository;

import com.nimvara.courses.model.CourseLessonProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseLessonProgressRepository extends JpaRepository<CourseLessonProgress, Long> {

    List<CourseLessonProgress> findByCourseEnrollmentId(Long courseEnrollmentId);

    Optional<CourseLessonProgress> findByCourseEnrollmentIdAndCourseLessonId(Long courseEnrollmentId, Long courseLessonId);

    long countByCourseEnrollmentIdAndCompletedTrue(Long courseEnrollmentId);
}
