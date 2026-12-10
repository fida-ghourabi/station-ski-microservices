package com.example.station.course.event;

import com.example.station.course.domain.CourseDetails;
import com.example.station.course.domain.CourseType;
import com.example.station.course.domain.Support;

import java.math.BigDecimal;
public class CourseCreatedEvent implements CourseDetailsEvent {
    private final String courseId;
    private final String name;
    private final int level;
    private final CourseType type;
    private final Support support;
    private final BigDecimal price;
    private final Long instructorId;
    private final Long pisteId;

    public CourseCreatedEvent(String courseId, CourseDetails details) {
        this.courseId = courseId;
        this.name = details.getName();
        this.level = details.getLevel();
        this.type = details.getType();
        this.support = details.getSupport();
        this.price = details.getPrice();
        this.instructorId = details.getInstructorId();
        this.pisteId = details.getPisteId();
    }

    public String getCourseId() { return courseId; }
    @Override
    public CourseDetails courseDetails() {
        return new CourseDetails(name, level, type, support, price, instructorId, pisteId);
    }

    @Override
    public boolean equals(Object other) {
        return hasSameEventContent(other);
    }

    @Override
    public int hashCode() {
        return eventContentHashCode();
    }
}
