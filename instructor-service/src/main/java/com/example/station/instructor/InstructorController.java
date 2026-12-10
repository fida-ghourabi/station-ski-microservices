package com.example.station.instructor;

import java.util.Map;
import java.util.List;
import java.util.stream.Collectors;

import javax.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/instructors")
public class InstructorController {
    private final InstructorRepository instructors;
    private final String instanceName;

    public InstructorController(InstructorRepository instructors,
                                @Value("${HOSTNAME:local-instructor}") String instanceName) {
        this.instructors = instructors;
        this.instanceName = instanceName;
    }

    @GetMapping
    public List<InstructorResponse> list() {
        return instructors.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(InstructorResponse::new)
                .collect(Collectors.toList());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InstructorResponse create(@Valid @RequestBody InstructorRequest request) {
        return new InstructorResponse(instructors.save(new Instructor(request.getFullName().trim())));
    }

    @GetMapping("/{id}")
    public InstructorResponse get(@PathVariable Long id) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'identifiant doit être positif");
        }
        Instructor instructor = instructors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Moniteur introuvable"));
        return new InstructorResponse(instructor);
    }

    @PutMapping("/{id}/status")
    public InstructorResponse changeStatus(@PathVariable Long id,
                                           @Valid @RequestBody InstructorStatusRequest request) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'identifiant doit être positif");
        }
        Instructor instructor = instructors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Moniteur introuvable"));
        instructor.setActive(request.getActive());
        return new InstructorResponse(instructors.save(instructor));
    }

    @GetMapping("/instance")
    public Map<String, String> instance() {
        return java.util.Collections.singletonMap("instance", instanceName);
    }
}
