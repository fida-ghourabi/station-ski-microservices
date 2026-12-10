package com.example.station.course.event;

import com.example.station.course.domain.CourseDetailsAccessor;

import java.util.Objects;

public interface CourseDetailsEvent extends CourseDetailsAccessor {
    String getCourseId();

    default boolean hasSameEventContent(Object other) {
        if (this == other) return true;
        if (other == null || getClass() != other.getClass()) return false;
        CourseDetailsEvent event = (CourseDetailsEvent) other;
        return Objects.equals(getCourseId(), event.getCourseId())
                && Objects.equals(courseDetails(), event.courseDetails());
    }

    default int eventContentHashCode() {
        return Objects.hash(getCourseId(), courseDetails());
    }
}
