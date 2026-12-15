package com.covoiturage.paiement.service;

import com.covoiturage.dto.PaiementRequest;
import com.covoiturage.dto.PaiementResponse;

public interface PaiementService {
    PaiementResponse payer(PaiementRequest request);
    PaiementResponse rembourser(Long reservationId);
}
