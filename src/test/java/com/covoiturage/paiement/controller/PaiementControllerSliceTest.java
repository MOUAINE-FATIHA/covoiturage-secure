package com.covoiturage.paiement.controller;

import com.covoiturage.paiement.dto.PaiementRequest;
import com.covoiturage.paiement.dto.PaiementResponse;
import com.covoiturage.exception.BusinessRuleException;
import com.covoiturage.exception.ForbiddenActionException;
import com.covoiturage.exception.ResourceNotFoundException;
import com.covoiturage.paiement.enums.ModePaiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import com.covoiturage.paiement.service.PaiementService;
import com.covoiturage.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaiementController.class)
@AutoConfigureMockMvc(addFilters = false)
class PaiementControllerSliceTest {
    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private PaiementService service;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;
    private final PaiementResponse paiement = new PaiementResponse(1L, 9L, new BigDecimal("84.75"),
            ModePaiement.CARTE, StatutPaiement.PAYE, LocalDateTime.of(2026, 1, 1, 12, 0), null);
    @Test
    void creerPaiementRetourne201EtJson() throws Exception {
        when(service.payer(new PaiementRequest(9L, ModePaiement.CARTE)))
                .thenReturn(paiement);

        mockMvc.perform(post("/api/paiements").contentType(MediaType.APPLICATION_JSON).content("{\"reservationId\":9,\"mode\":\"CARTE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.reservationId").value(9))
                .andExpect(jsonPath("$.montant").value(84.75))
                .andExpect(jsonPath("$.mode").value("CARTE"))
                .andExpect(jsonPath("$.statut").value("PAYE"));
    }

    @Test
    void requetesInvalidesSontRejetees() throws Exception {
        for (String body : List.of("{}", "{\"reservationId\":0,\"mode\":\"CARTE\"}",
                "{\"reservationId\":9,\"mode\":\"INCONNU\"}",
                "{\"reservationId\":9,\"mode\":\"CARTE\",\"montant\":1}")) {
            mockMvc.perform(post("/api/paiements").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(400));
        }
        verifyNoInteractions(service);
    }

    @Test
    void consulterPaiementRetourneJson() throws Exception {
        when(service.trouver(1L)).thenReturn(paiement);
        mockMvc.perform(get("/api/paiements/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.reservationId").value(9));
    }
    @Test
    void listerPaiementsAcceptePagination() throws Exception {
        var pageable = PageRequest.of(1, 5);
        when(service.mesPaiements(pageable)).thenReturn(new PageImpl<>(List.of(paiement), pageable, 6));
        mockMvc.perform(get("/api/paiements/mes-paiements").param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.totalElements").value(6));
    }

    @Test
    void rembourserRetournePaiementRembourse() throws Exception {
        var rembourse = new PaiementResponse(1L, 9L, new BigDecimal("84.75"), ModePaiement.CARTE,
                StatutPaiement.REMBOURSE, LocalDateTime.of(2026, 1, 1, 12, 0),
                LocalDateTime.of(2026, 1, 2, 12, 0));
        when(service.rembourserPaiement(1L)).thenReturn(rembourse);
        mockMvc.perform(post("/api/paiements/1/remboursement"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REMBOURSE"))
                .andExpect(jsonPath("$.dateRemboursement").exists());
    }

    @Test
    void erreursDuServiceOntLesCodesAttendus() throws Exception {
        when(service.trouver(1L)).thenThrow(new ResourceNotFoundException("Paiement introuvable"));
        when(service.trouver(2L)).thenThrow(new ForbiddenActionException("Acces interdit"));
        when(service.rembourserPaiement(3L)).thenThrow(new BusinessRuleException("Remboursement impossible"));

        mockMvc.perform(get("/api/paiements/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.type").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Paiement introuvable"))
                .andExpect(jsonPath("$.chemin").value("/api/paiements/1"))
                .andExpect(jsonPath("$.timestamp").exists());
        mockMvc.perform(get("/api/paiements/2"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.chemin").value("/api/paiements/2"));
        mockMvc.perform(post("/api/paiements/3/remboursement"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.message").value("Remboursement impossible"));
    }
}