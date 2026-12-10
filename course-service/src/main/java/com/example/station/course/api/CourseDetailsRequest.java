package com.example.station.course.api;

import com.example.station.course.domain.CourseDetails;
import com.example.station.course.domain.CourseType;
import com.example.station.course.domain.Support;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

public class CourseDetailsRequest {
    @NotBlank
    @Size(max = 120)
    private String name;

    @Positive
    private int level;

    @NotNull
    private CourseType type;

    @NotNull
    private Support support;

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal price;

    @NotNull
    @Positive
    private Long instructorId;

    @NotNull
    @Positive
    private Long pisteId;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public CourseType getType() { return type; }
    public void setType(CourseType type) { this.type = type; }
    public Support getSupport() { return support; }
    public void setSupport(Support support) { this.support = support; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public Long getInstructorId() { return instructorId; }
    public void setInstructorId(Long instructorId) { this.instructorId = instructorId; }
    public Long getPisteId() { return pisteId; }
    public void setPisteId(Long pisteId) { this.pisteId = pisteId; }

    public CourseDetails toCourseDetails() {
        return new CourseDetails(name, level, type, support, price, instructorId, pisteId);
    }
}
