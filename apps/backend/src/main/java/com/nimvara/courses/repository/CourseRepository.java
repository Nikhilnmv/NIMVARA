package com.nimvara.courses.repository;

import com.nimvara.courses.model.Course;
import com.nimvara.courses.model.CoursePublishStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseRepository extends JpaRepository<Course, Long> {

    Optional<Course> findBySlug(String slug);

    List<Course> findByPublishStatusOrderByCreatedAtDesc(CoursePublishStatus publishStatus);

    List<Course> findByCreatedByUserIdOrderByCreatedAtDesc(Long createdByUserId);

    List<Course> findAllByOrderByCreatedAtDesc();
}
