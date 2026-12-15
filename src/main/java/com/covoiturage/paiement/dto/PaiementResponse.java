package com.covoiturage.paiement.dto;

import com.covoiturage.paiement.enums.ModePaiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaiementResponse(
        Long id,
        Long reservationId,
        BigDecimal montant,
        ModePaiement mode,
        StatutPaiement statut,
        LocalDateTime datePaiement,
        LocalDateTime dateRemboursement
) {}
