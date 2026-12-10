package com.example.station.course.event;

import java.util.Objects;

public class CourseArchivedEvent {
    private final String courseId;

    public CourseArchivedEvent(String courseId) {
        this.courseId = courseId;
    }

    public String getCourseId() { return courseId; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof CourseArchivedEvent)) return false;
        CourseArchivedEvent event = (CourseArchivedEvent) other;
        return Objects.equals(courseId, event.courseId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(courseId);
    }
}
