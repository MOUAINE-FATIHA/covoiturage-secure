package com.covoiturage.paiement.dto;

import com.covoiturage.paiement.enums.ModePaiement;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PaiementRequest(
        @NotNull @Positive Long reservationId,
        @NotNull ModePaiement mode
) {
    @JsonAnySetter
    void rejectUnknownField(String field, Object value) {
        throw new IllegalArgumentException("Champ inattendu dans la demande de paiement : " + field);
    }
}
