package com.covoiturage.paiement.service.impl;

import com.covoiturage.dto.ReservationResponse;
import com.covoiturage.enums.Role;
import com.covoiturage.enums.StatutReservation;
import com.covoiturage.exception.BusinessRuleException;
import com.covoiturage.exception.ForbiddenActionException;
import com.covoiturage.exception.ResourceNotFoundException;
import com.covoiturage.paiement.dto.PaiementRequest;
import com.covoiturage.paiement.entity.Paiement;
import com.covoiturage.paiement.enums.ModePaiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import com.covoiturage.paiement.mapper.PaiementMapper;
import com.covoiturage.paiement.mapper.PaiementMapperImpl;
import com.covoiturage.paiement.repository.PaiementRepository;
import com.covoiturage.security.AuthenticatedUser;
import com.covoiturage.service.ReservationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaiementServiceImplTest {
    @Mock PaiementRepository paiementRepository;
    @Mock ReservationService reservationService;
    @Spy PaiementMapper mapper = new PaiementMapperImpl();
    @InjectMocks PaiementServiceImpl service;
    @BeforeEach
    void authenticatePassenger() {
        authenticate(Role.PASSAGER);
    }
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }
    private void authenticate(Role role) {
        AuthenticatedUser user = new AuthenticatedUser(100L, "user@test.com", "pwd", role, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
    private ReservationResponse reservation(long id, StatutReservation statut) {
        return new ReservationResponse(id, 5L, 3L, 10L, 11L, 1,
                new BigDecimal("84.75"), LocalDateTime.now(), statut);
    }
    //payer
    @Test
    void payerAcceptePaiementValide() {
        when(reservationService.findById(9L)).thenReturn(reservation(9L, StatutReservation.CONFIRMEE));
        when(paiementRepository.saveAndFlush(any(Paiement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        var response = service.payer(new PaiementRequest(9L, ModePaiement.CARTE));
        assertEquals(new BigDecimal("84.75"), response.montant());
        assertEquals(ModePaiement.CARTE, response.mode());
        assertEquals(StatutPaiement.PAYE, response.statut());
        verify(paiementRepository).saveAndFlush(argThat(paiement ->
                paiement.getReservationId().equals(9L)
                        && paiement.getMontant().equals(new BigDecimal("84.75"))
                        && paiement.getMode() == ModePaiement.CARTE
                        && paiement.getStatut() == StatutPaiement.PAYE));
    }
    @Test
    void payerRefuseDoublePaiement() {
        when(reservationService.findById(9L)).thenReturn(reservation(9L, StatutReservation.CONFIRMEE));
        when(paiementRepository.existsByReservationIdAndStatut(9L, StatutPaiement.PAYE)).thenReturn(true);

        assertThrows(BusinessRuleException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));
        verify(paiementRepository, never()).saveAndFlush(any(Paiement.class));
    }

    @Test
    void payerRefuseDeuxPaiementsSimultanes() {
        when(reservationService.findById(9L)).thenReturn(reservation(9L, StatutReservation.CONFIRMEE));
        when(paiementRepository.saveAndFlush(any(Paiement.class)))
                .thenThrow(new DataIntegrityViolationException("uk_paiements_reservation_paye"));
        assertThrows(BusinessRuleException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));
    }

    @Test
    void payerRefuseReservationDUnAutrePassager() {
        when(reservationService.findById(9L)).thenThrow(new ForbiddenActionException("Pas le propriétaire"));
        assertThrows(ForbiddenActionException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));
        verifyNoInteractions(paiementRepository);
    }
    @Test
    void payerRefuseReservationInexistante() {
        when(reservationService.findById(8L)).thenThrow(new ResourceNotFoundException("Reservation not found"));
        assertThrows(ResourceNotFoundException.class,
                () -> service.payer(new PaiementRequest(8L, ModePaiement.CARTE)));
        verifyNoInteractions(paiementRepository);
    }

    @Test
    void payerRefuseConducteur() {
        SecurityContextHolder.clearContext();
        authenticate(Role.CONDUCTEUR);
        assertThrows(ForbiddenActionException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));
        verifyNoInteractions(reservationService, paiementRepository);
    }

    @Test
    void payerRefuseReservationAnnulee() {
        when(reservationService.findById(9L)).thenReturn(reservation(9L, StatutReservation.ANNULEE));

        assertThrows(BusinessRuleException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));
        verify(paiementRepository, never()).saveAndFlush(any(Paiement.class));
    }

    //rembourser
    @Test
    void rembourserPaiementAcceptePaiementPaye() {
        Paiement paiement = new Paiement(9L, new BigDecimal("84.75"), ModePaiement.CARTE);
        when(paiementRepository.findReservationIdById(20L)).thenReturn(Optional.of(9L));
        when(reservationService.findById(9L)).thenReturn(reservation(9L, StatutReservation.ANNULEE));
        when(paiementRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(paiement));
        var response = service.rembourserPaiement(20L);
        assertEquals(StatutPaiement.REMBOURSE, response.statut());
        assertNotNull(response.dateRemboursement());
    }
    @Test
    void rembourserPaiementRefusePaiementDejaRembourse() {
        Paiement paiement = new Paiement(9L, new BigDecimal("84.75"), ModePaiement.CARTE);
        paiement.rembourser();
        when(paiementRepository.findReservationIdById(20L)).thenReturn(Optional.of(9L));
        when(reservationService.findById(9L)).thenReturn(reservation(9L, StatutReservation.ANNULEE));
        when(paiementRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(paiement));
        assertThrows(BusinessRuleException.class, () -> service.rembourserPaiement(20L));
    }

    @Test
    void rembourserPaiementRefuseReservationNonAnnulee() {
        when(paiementRepository.findReservationIdById(20L)).thenReturn(Optional.of(9L));
        when(reservationService.findById(9L)).thenReturn(reservation(9L, StatutReservation.CONFIRMEE));
        assertThrows(BusinessRuleException.class, () -> service.rembourserPaiement(20L));
        verify(paiementRepository, never()).findByIdForUpdate(any());
    }
    @Test
    void rembourserPaiementRefusePaiementInconnu() {
        when(paiementRepository.findReservationIdById(20L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.rembourserPaiement(20L));
        verifyNoInteractions(reservationService);
    }

    //consultation
    @Test
    void trouverRetournePaiementDuPassager() {
        Paiement paiement = new Paiement(9L, new BigDecimal("84.75"), ModePaiement.ESPECES);
        when(paiementRepository.findById(20L)).thenReturn(Optional.of(paiement));
        when(reservationService.findById(9L)).thenReturn(reservation(9L, StatutReservation.CONFIRMEE));
        var response = service.trouver(20L);
        assertEquals(9L, response.reservationId());
        assertEquals(ModePaiement.ESPECES, response.mode());
    }
    @Test
    void trouverRefusePaiementDUnAutrePassager() {
        Paiement paiement = new Paiement(9L, new BigDecimal("84.75"), ModePaiement.CARTE);
        when(paiementRepository.findById(20L)).thenReturn(Optional.of(paiement));
        when(reservationService.findById(9L)).thenThrow(new ForbiddenActionException("Pas le propriétaire"));
        assertThrows(ForbiddenActionException.class, () -> service.trouver(20L));
    }

    @Test
    void trouverRefusePaiementInconnu() {
        when(paiementRepository.findById(20L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.trouver(20L));
        verifyNoInteractions(reservationService);
    }

    @Test
    void mesPaiementsRetournePageVideSansReservation() {
        var pageable = PageRequest.of(0, 5);
        when(reservationService.findAll()).thenReturn(List.of());
        var page = service.mesPaiements(pageable);
        assertEquals(0, page.getTotalElements());
        verifyNoInteractions(paiementRepository);
    }
    @Test
    void mesPaiementsCherchePaiementsDesReservationsDuPassager() {
        var pageable = PageRequest.of(0, 5);
        Paiement paiement = new Paiement(9L, new BigDecimal("84.75"), ModePaiement.CARTE);
        when(reservationService.findAll()).thenReturn(List.of(reservation(9L, StatutReservation.CONFIRMEE)));
        when(paiementRepository.findByReservationIdIn(List.of(9L), pageable))
                .thenReturn(new PageImpl<>(List.of(paiement), pageable, 1));
        var page = service.mesPaiements(pageable);
        assertEquals(1, page.getTotalElements());
        assertEquals(9L, page.getContent().get(0).reservationId());
    }
}
