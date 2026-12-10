package com.example.station.piste;

import java.util.List;

import javax.validation.Valid;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pistes")
@SecurityRequirement(name = "GatewayApiKey")
public class PisteController {
    private final PisteService pistes;

    public PisteController(PisteService pistes) {
        this.pistes = pistes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PisteResponse create(@Valid @RequestBody PisteRequest request) {
        return pistes.create(request);
    }

    @GetMapping
    public List<PisteResponse> list() {
        return pistes.list();
    }

    @GetMapping("/{id}")
    public PisteResponse get(@PathVariable Long id) {
        return pistes.get(id);
    }

    @PutMapping("/{id}")
    public PisteResponse update(@PathVariable Long id, @Valid @RequestBody PisteRequest request) {
        return pistes.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        pistes.delete(id);
    }
}
