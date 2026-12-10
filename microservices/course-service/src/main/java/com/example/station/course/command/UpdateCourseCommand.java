package com.example.station.course.command;

import com.example.station.course.domain.CourseDetails;
import com.example.station.course.domain.CourseDetailsAccessor;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

public class UpdateCourseCommand implements CourseDetailsAccessor {
    @TargetAggregateIdentifier
    private final String courseId;
    private final CourseDetails details;

    public UpdateCourseCommand(String courseId, CourseDetails details) {
        this.courseId = courseId;
        this.details = details;
    }

    public String getCourseId() { return courseId; }
    @Override
    public CourseDetails courseDetails() { return details; }
}
