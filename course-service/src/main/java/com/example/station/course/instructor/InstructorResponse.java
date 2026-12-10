package com.example.station.course.instructor;

public class InstructorResponse {
    private Long id;
    private String fullName;
    private Boolean active;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
