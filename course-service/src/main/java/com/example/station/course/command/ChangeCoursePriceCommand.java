package com.example.station.course.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.math.BigDecimal;

public class ChangeCoursePriceCommand {
    @TargetAggregateIdentifier
    private final String courseId;
    private final BigDecimal price;

    public ChangeCoursePriceCommand(String courseId, BigDecimal price) {
        this.courseId = courseId;
        this.price = price;
    }

    public String getCourseId() { return courseId; }
    public BigDecimal getPrice() { return price; }
}
