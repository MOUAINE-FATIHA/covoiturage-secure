package com.covoiturage.controller;

import com.covoiturage.dto.ReservationResponse;
import com.covoiturage.dto.TrajetRequest;
import com.covoiturage.dto.TrajetResponse;
import com.covoiturage.service.TrajetService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/trajets")
@SecurityRequirement(name = "bearerAuth")
public class TrajetController {

    private final TrajetService service;

    public TrajetController(TrajetService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public TrajetResponse create(@Valid @RequestBody TrajetRequest request) {
        return service.create(request);
    }

    @GetMapping
    public List<TrajetResponse> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public TrajetResponse findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/search")
    public Page<TrajetResponse> search(
            @RequestParam String depart,
            @RequestParam String arrivee,
            @RequestParam LocalDate date,
            @RequestParam(defaultValue = "1") int nombrePlaces,
            @RequestParam(required = false) BigDecimal prixMax,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.unsorted());
        return service.search(depart, arrivee, date, nombrePlaces, prixMax, pageable);
    }

    @PatchMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public void cancel(@PathVariable Long id) {
        service.cancel(id);
    }

    @PatchMapping("/{id}/finish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public void finish(@PathVariable Long id) {
        service.finish(id);
    }

    @GetMapping("/{id}/reservations")
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public List<ReservationResponse> reservations(@PathVariable Long id) {
        return service.reservations(id);
    }
}
