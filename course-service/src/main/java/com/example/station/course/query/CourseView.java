package com.example.station.course.query;

import com.example.station.course.domain.CourseType;
import com.example.station.course.domain.CourseDetails;
import com.example.station.course.domain.Support;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Id;
import javax.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "course_read_model")
public class CourseView {
    @Id
    private String courseId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false)
    private int level;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private CourseType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Support support;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Long instructorId;

    private Long pisteId;

    @Column(nullable = false)
    private boolean archived;

    protected CourseView() {
    }

    public CourseView(String courseId, CourseDetails details, boolean archived) {
        this.courseId = courseId;
        this.name = details.getName();
        this.level = details.getLevel();
        this.type = details.getType();
        this.support = details.getSupport();
        this.price = details.getPrice();
        this.instructorId = details.getInstructorId();
        this.pisteId = details.getPisteId();
        this.archived = archived;
    }

    public String getCourseId() { return courseId; }
    public String getName() { return name; }
    public int getLevel() { return level; }
    public CourseType getType() { return type; }
    public Support getSupport() { return support; }
    public BigDecimal getPrice() { return price; }
    public Long getInstructorId() { return instructorId; }
    public Long getPisteId() { return pisteId; }
    public boolean isArchived() { return archived; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setArchived(boolean archived) { this.archived = archived; }
    public void updateDetails(String name, int level, CourseType type, Support support, BigDecimal price,
                              Long instructorId, Long pisteId) {
        this.name = name;
        this.level = level;
        this.type = type;
        this.support = support;
        this.price = price;
        this.instructorId = instructorId;
        this.pisteId = pisteId;
    }
}
