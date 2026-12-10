package com.example.station.course.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public class ArchiveCourseCommand {
    @TargetAggregateIdentifier
    private final String courseId;

    public ArchiveCourseCommand(String courseId) {
        this.courseId = courseId;
    }

    public String getCourseId() { return courseId; }
}
