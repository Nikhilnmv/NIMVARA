package com.nimvara.courses.repository;

import com.nimvara.courses.model.CourseEnrollment;
import com.nimvara.courses.model.CourseEnrollmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseEnrollmentRepository extends JpaRepository<CourseEnrollment, Long> {

    Optional<CourseEnrollment> findByUserIdAndCourseId(Long userId, Long courseId);

    boolean existsByUserIdAndCourseId(Long userId, Long courseId);

    List<CourseEnrollment> findByUserIdOrderByJoinedAtDesc(Long userId);

    long countByCourseId(Long courseId);

    long countByCourseIdAndStatus(Long courseId, CourseEnrollmentStatus status);
}
