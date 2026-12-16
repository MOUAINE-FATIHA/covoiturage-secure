package com.covoiturage.paiement.controller;

import com.covoiturage.dto.PaiementResponse;
import com.covoiturage.paiement.dto.PaiementRequest;
import com.covoiturage.paiement.enums.ModePaiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import com.covoiturage.paiement.service.PaiementService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaiementControllerTest {
    @Mock
    private PaiementService service;

    @InjectMocks
    private PaiementController controller;

    private final PaiementResponse paiement = new PaiementResponse(1L, 9L, new BigDecimal("84.75"),
            ModePaiement.CARTE, StatutPaiement.PAYE, LocalDateTime.of(2026, 1, 1, 12, 0), null);

    @Test
    void payerTransmetReservationEtModeAuService() {
        var request = new PaiementRequest(9L, ModePaiement.CARTE);
        var serviceRequest = new com.covoiturage.dto.PaiementRequest(9L, ModePaiement.CARTE);
        when(service.payer(serviceRequest)).thenReturn(paiement);

        assertSame(paiement, controller.payer(request));
        verify(service).payer(serviceRequest);
    }

    @Test
    void trouverEtRembourserTransmettentIdentifiantDuPaiement() {
        when(service.trouver(1L)).thenReturn(paiement);
        when(service.rembourserPaiement(1L)).thenReturn(paiement);

        assertSame(paiement, controller.trouver(1L));
        assertSame(paiement, controller.rembourserPaiement(1L));
    }

    @Test
    void mesPaiementsTransmetPagination() {
        var pageable = PageRequest.of(1, 5);
        var page = new PageImpl<>(List.of(paiement), pageable, 6);
        when(service.mesPaiements(pageable)).thenReturn(page);

        assertEquals(page, controller.mesPaiements(pageable));
        verify(service).mesPaiements(pageable);
    }
}
