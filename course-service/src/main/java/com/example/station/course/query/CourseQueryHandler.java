package com.example.station.course.query;

import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.NoSuchElementException;

@Component
public class CourseQueryHandler {
    private final CourseViewRepository courses;

    public CourseQueryHandler(CourseViewRepository courses) {
        this.courses = courses;
    }

    @QueryHandler
    public CourseView handle(CourseByIdQuery query) {
        return courses.findById(query.getCourseId())
                .orElseThrow(() -> new NoSuchElementException("Cours introuvable"));
    }

    @QueryHandler
    public List<CourseView> handle(ListCoursesQuery query) {
        List<CourseView> results = courses.findAll();
        if (query.isIncludeArchived()) {
            return results;
        }
        return results.stream().filter(course -> !course.isArchived()).collect(java.util.stream.Collectors.toList());
    }
}
