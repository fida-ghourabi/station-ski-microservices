package com.example.station.course.query;

import com.example.station.course.event.CourseArchivedEvent;
import com.example.station.course.domain.CourseDetails;
import com.example.station.course.event.CourseCreatedEvent;
import com.example.station.course.event.CoursePriceChangedEvent;
import com.example.station.course.event.CourseUpdatedEvent;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CourseProjection {
    private final CourseViewRepository courses;

    public CourseProjection(CourseViewRepository courses) {
        this.courses = courses;
    }

    @EventHandler
    @Transactional
    public void on(CourseCreatedEvent event) {
        CourseDetails details = new CourseDetails(event.getName(), event.getLevel(), event.getType(),
                event.getSupport(), event.getPrice(), event.getInstructorId(), event.getPisteId());
        CourseView course = new CourseView(event.getCourseId(), details, false);
        courses.save(course);
    }

    @EventHandler
    @Transactional
    public void on(CoursePriceChangedEvent event) {
        CourseView course = find(event.getCourseId());
        course.setPrice(event.getPrice());
        courses.save(course);
    }

    @EventHandler
    @Transactional
    public void on(CourseUpdatedEvent event) {
        CourseView course = find(event.getCourseId());
        course.updateDetails(event.getName(), event.getLevel(), event.getType(), event.getSupport(),
                event.getPrice(), event.getInstructorId(), event.getPisteId());
        courses.save(course);
    }

    @EventHandler
    @Transactional
    public void on(CourseArchivedEvent event) {
        CourseView course = find(event.getCourseId());
        course.setArchived(true);
        courses.save(course);
    }

    private CourseView find(String courseId) {
        return courses.findById(courseId)
                .orElseThrow(() -> new IllegalStateException("Projection de cours absente pour " + courseId));
    }
}
