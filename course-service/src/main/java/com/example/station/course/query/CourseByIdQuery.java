package com.example.station.course.query;

public class CourseByIdQuery {
    private final String courseId;

    public CourseByIdQuery(String courseId) {
        this.courseId = courseId;
    }

    public String getCourseId() {
        return courseId;
    }
}
