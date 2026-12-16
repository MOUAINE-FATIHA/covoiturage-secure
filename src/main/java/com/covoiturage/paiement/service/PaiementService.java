package com.covoiturage.paiement.service;

import com.covoiturage.paiement.dto.PaiementRequest;
import com.covoiturage.paiement.dto.PaiementResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
public interface PaiementService {
    PaiementResponse payer(PaiementRequest request);
    PaiementResponse trouver(Long id);
    Page<PaiementResponse> mesPaiements(Pageable pageable);
    PaiementResponse rembourserPaiement(Long id);
}