package com.example.station.course.event;

import java.math.BigDecimal;
import java.util.Objects;

public class CoursePriceChangedEvent {
    private final String courseId;
    private final BigDecimal price;

    public CoursePriceChangedEvent(String courseId, BigDecimal price) {
        this.courseId = courseId;
        this.price = price;
    }

    public String getCourseId() { return courseId; }
    public BigDecimal getPrice() { return price; }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof CoursePriceChangedEvent)) return false;
        CoursePriceChangedEvent event = (CoursePriceChangedEvent) other;
        return Objects.equals(courseId, event.courseId) && Objects.equals(price, event.price);
    }

    @Override
    public int hashCode() {
        return Objects.hash(courseId, price);
    }
}
