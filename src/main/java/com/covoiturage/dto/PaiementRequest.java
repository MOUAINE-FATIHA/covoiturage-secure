package com.covoiturage.dto;

import com.covoiturage.paiement.enums.ModePaiement;
import jakarta.validation.constraints.NotNull;

public record PaiementRequest(
        @NotNull Long reservationId,
        @NotNull ModePaiement mode
) {}
