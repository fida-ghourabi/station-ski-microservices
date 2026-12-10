package com.example.station.instructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class InstructorRequest {
    @NotBlank
    @Size(max = 120)
    private String fullName;

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }
}
