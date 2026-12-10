package com.example.station.instructor;

public class InstructorResponse {
    private Long id;
    private String fullName;
    private boolean active;

    public InstructorResponse() {
    }

    public InstructorResponse(Instructor instructor) {
        this.id = instructor.getId();
        this.fullName = instructor.getFullName();
        this.active = instructor.isActive();
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public boolean isActive() {
        return active;
    }
}
