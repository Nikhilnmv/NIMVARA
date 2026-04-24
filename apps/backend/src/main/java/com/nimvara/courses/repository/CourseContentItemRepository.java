package com.nimvara.courses.repository;

import com.nimvara.courses.model.CourseContentItem;
import com.nimvara.courses.model.CourseContentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CourseContentItemRepository extends JpaRepository<CourseContentItem, Long> {

    List<CourseContentItem> findByCourseLessonIdOrderBySortOrderAsc(Long courseLessonId);

    long countByCourseLessonId(Long courseLessonId);

    long countByContentType(CourseContentType contentType);
}
