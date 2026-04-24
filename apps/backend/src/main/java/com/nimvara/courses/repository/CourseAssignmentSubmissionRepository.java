package com.nimvara.courses.repository;

import com.nimvara.courses.model.CourseAssignmentSubmission;
import com.nimvara.courses.model.CourseAssignmentSubmissionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseAssignmentSubmissionRepository extends JpaRepository<CourseAssignmentSubmission, Long> {

    Optional<CourseAssignmentSubmission> findByCourseAssignmentIdAndCourseEnrollmentId(Long courseAssignmentId, Long courseEnrollmentId);

    List<CourseAssignmentSubmission> findByCourseEnrollmentIdOrderByUpdatedAtDesc(Long courseEnrollmentId);

    List<CourseAssignmentSubmission> findByCourseAssignmentIdAndStatus(Long courseAssignmentId, CourseAssignmentSubmissionStatus status);
}
