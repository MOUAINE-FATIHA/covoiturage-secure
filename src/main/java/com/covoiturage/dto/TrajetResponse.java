package com.covoiturage.dto;

import com.covoiturage.enums.StatutTrajet;
import java.math.BigDecimal;
import java.util.List;

public record TrajetResponse(
        Long id,
        Long conducteurId,
        Long vehiculeId,
        int placesProposees,
        StatutTrajet statut,
        List<PointArretResponse> pointsArret,
        ConducteurResponse conducteur,
        VehiculeResponse vehicule,
        int placesRestantes,
        BigDecimal prixSegment
) {}
