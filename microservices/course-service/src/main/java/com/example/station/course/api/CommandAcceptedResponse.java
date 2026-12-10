package com.example.station.course.api;

public class CommandAcceptedResponse {
    private final String courseId;
    private final String status;

    public CommandAcceptedResponse(String courseId) {
        this.courseId = courseId;
        this.status = "ACCEPTED";
    }

    public String getCourseId() { return courseId; }
    public String getStatus() { return status; }
}
