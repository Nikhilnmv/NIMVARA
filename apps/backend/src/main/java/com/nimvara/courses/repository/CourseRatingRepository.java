package com.nimvara.courses.repository;

import com.nimvara.courses.model.CourseRating;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CourseRatingRepository extends JpaRepository<CourseRating, Long> {

    Optional<CourseRating> findByCourseIdAndUserId(Long courseId, Long userId);

    boolean existsByCourseIdAndUserId(Long courseId, Long userId);

    List<CourseRating> findByCourseId(Long courseId);

    long countByCourseId(Long courseId);

    @Query("SELECT COALESCE(AVG(r.ratingValue), 0) FROM CourseRating r WHERE r.courseId = :courseId")
    Double averageRatingByCourseId(Long courseId);
}
