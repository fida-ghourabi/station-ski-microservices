package com.example.station.course.domain;

import java.math.BigDecimal;

public interface CourseDetailsAccessor {
    CourseDetails courseDetails();

    default String getName() { return courseDetails().getName(); }
    default int getLevel() { return courseDetails().getLevel(); }
    default CourseType getType() { return courseDetails().getType(); }
    default Support getSupport() { return courseDetails().getSupport(); }
    default BigDecimal getPrice() { return courseDetails().getPrice(); }
    default Long getInstructorId() { return courseDetails().getInstructorId(); }
    default Long getPisteId() { return courseDetails().getPisteId(); }
}
