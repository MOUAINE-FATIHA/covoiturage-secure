package com.covoiturage.controller;

import com.covoiturage.dto.ConducteurRequest;
import com.covoiturage.dto.ConducteurResponse;
import com.covoiturage.service.ConducteurService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/conducteurs")
@SecurityRequirement(name = "bearerAuth")
public class ConducteurController {

    private final ConducteurService service;

    public ConducteurController(ConducteurService service) {
        this.service = service;
    }

    @GetMapping
    public List<ConducteurResponse> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public ConducteurResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/search")
    public List<ConducteurResponse> search(@RequestParam String keyword) {
        return service.search(keyword);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public ConducteurResponse update(@PathVariable Long id, @Valid @RequestBody ConducteurRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
