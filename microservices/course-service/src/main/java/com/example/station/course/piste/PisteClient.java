package com.example.station.course.piste;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "piste-service", path = "/api/pistes")
public interface PisteClient {
    @GetMapping("/{id}")
    PisteResponse getById(@PathVariable("id") Long id);
}
