package com.covoiturage.paiement.controller;

import com.covoiturage.dto.PaiementResponse;
import com.covoiturage.paiement.dto.PaiementRequest;
import com.covoiturage.paiement.service.PaiementService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/paiements")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('PASSAGER')")
public class PaiementController {

    private final PaiementService paiementService;

    public PaiementController(PaiementService paiementService) {
        this.paiementService = paiementService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaiementResponse payer(@Valid @RequestBody PaiementRequest request) {
        return paiementService.payer(new com.covoiturage.dto.PaiementRequest(
                request.reservationId(), request.mode()));
    }

    @GetMapping("/{id}")
    public PaiementResponse trouver(@PathVariable Long id) {
        return paiementService.trouver(id);
    }

    @GetMapping("/mes-paiements")
    public Page<PaiementResponse> mesPaiements(Pageable pageable) {
        return paiementService.mesPaiements(pageable);
    }

    @PostMapping("/{id}/remboursement")
    public PaiementResponse rembourserPaiement(@PathVariable Long id) {
        return paiementService.rembourserPaiement(id);
    }

    @PatchMapping("/reservations/{reservationId}/rembourser")
    public PaiementResponse rembourser(@PathVariable Long reservationId) {
        return paiementService.rembourser(reservationId);
    }
}
