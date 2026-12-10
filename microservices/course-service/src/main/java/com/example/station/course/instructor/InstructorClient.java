package com.example.station.course.instructor;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "instructor-service", path = "/api/instructors")
public interface InstructorClient {
    @GetMapping("/{id}")
    InstructorResponse getById(@PathVariable("id") Long id);
}
