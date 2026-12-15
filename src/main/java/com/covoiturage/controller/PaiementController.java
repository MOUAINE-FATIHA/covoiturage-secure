package com.covoiturage.controller;

import com.covoiturage.dto.PaiementRequest;
import com.covoiturage.dto.PaiementResponse;
import com.covoiturage.paiement.service.PaiementService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/paiements")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('PASSAGER')")
public class PaiementController {
    private final PaiementService service;

    public PaiementController(PaiementService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaiementResponse payer(@Valid @RequestBody PaiementRequest request) {
        return service.payer(request);
    }

    @PatchMapping("/reservations/{reservationId}/rembourser")
    public PaiementResponse rembourser(@PathVariable Long reservationId) {
        return service.rembourser(reservationId);
    }
}
