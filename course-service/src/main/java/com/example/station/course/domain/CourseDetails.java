package com.example.station.course.domain;

import java.math.BigDecimal;
import java.util.Objects;

/** Values shared by course commands and domain events. */
public final class CourseDetails implements CourseDetailsAccessor {
    private final String name;
    private final int level;
    private final CourseType type;
    private final Support support;
    private final BigDecimal price;
    private final Long instructorId;
    private final Long pisteId;

    public CourseDetails(String name, int level, CourseType type, Support support, BigDecimal price,
                         Long instructorId, Long pisteId) {
        this.name = name;
        this.level = level;
        this.type = type;
        this.support = support;
        this.price = price;
        this.instructorId = instructorId;
        this.pisteId = pisteId;
    }

    @Override
    public CourseDetails courseDetails() { return this; }

    public String getName() { return name; }
    public int getLevel() { return level; }
    public CourseType getType() { return type; }
    public Support getSupport() { return support; }
    public BigDecimal getPrice() { return price; }
    public Long getInstructorId() { return instructorId; }
    public Long getPisteId() { return pisteId; }

    public CourseDetails withTrimmedName() {
        return new CourseDetails(name.trim(), level, type, support, price, instructorId, pisteId);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof CourseDetails)) return false;
        CourseDetails details = (CourseDetails) other;
        return level == details.level && Objects.equals(name, details.name) && type == details.type
                && support == details.support && Objects.equals(price, details.price)
                && Objects.equals(instructorId, details.instructorId) && Objects.equals(pisteId, details.pisteId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, level, type, support, price, instructorId, pisteId);
    }
}

