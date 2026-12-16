package com.covoiturage.service.impl;

import com.covoiturage.dto.PaiementRequest;
import com.covoiturage.entity.Passager;
import com.covoiturage.entity.Reservation;
import com.covoiturage.enums.Role;
import com.covoiturage.enums.StatutReservation;
import com.covoiturage.exception.BusinessRuleException;
import com.covoiturage.exception.ForbiddenActionException;
import com.covoiturage.paiement.entity.Paiement;
import com.covoiturage.paiement.enums.ModePaiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import com.covoiturage.paiement.repository.PaiementRepository;
import com.covoiturage.paiement.service.impl.PaiementServiceImpl;
import com.covoiturage.repository.PassagerRepository;
import com.covoiturage.repository.ReservationRepository;
import com.covoiturage.security.AuthenticatedUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaiementServiceImplTest {

    @Mock
    PaiementRepository paiementRepository;
    @Mock
    ReservationRepository reservationRepository;
    @Mock
    PassagerRepository passagerRepository;

    @InjectMocks
    PaiementServiceImpl service;

    private Passager passager;

    @BeforeEach
    void authenticatePassenger() {
        passager = passenger(5L);
        authenticate(Role.PASSAGER, passager);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(Role role, Passager passenger) {
        AuthenticatedUser user = new AuthenticatedUser(100L, "passager@test.com", "pwd", role, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        if (passenger != null) {
            lenient().when(passagerRepository.findByUtilisateur_Id(100L)).thenReturn(Optional.of(passenger));
        }
    }

    private Passager passenger(long id) {
        Passager passenger = new Passager();
        passenger.setId(id);
        return passenger;
    }

    private Reservation reservation(long id, Passager owner, StatutReservation statut) {
        Reservation reservation = new Reservation();
        reservation.setId(id);
        reservation.setPassager(owner);
        reservation.setStatut(statut);
        reservation.setMontantTotal(new BigDecimal("84.75"));
        return reservation;
    }

    @Test
    void payerAcceptePaiementValide() {
        Reservation reservation = reservation(9L, passager, StatutReservation.CONFIRMEE);
        when(reservationRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(reservation));
        when(paiementRepository.existsByReservationIdAndStatut(9L, StatutPaiement.PAYE))
                .thenReturn(false);
        when(paiementRepository.save(any(Paiement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.payer(new PaiementRequest(9L, ModePaiement.CARTE));

        assertEquals(new BigDecimal("84.75"), response.montant());
        assertEquals(ModePaiement.CARTE, response.mode());
        assertEquals(StatutPaiement.PAYE, response.statut());
        verify(paiementRepository).save(argThat(paiement ->
                paiement.getReservationId().equals(9L)
                        && paiement.getMontant().equals(new BigDecimal("84.75"))
                        && paiement.getMode() == ModePaiement.CARTE
                        && paiement.getStatut() == StatutPaiement.PAYE));
    }

    @Test
    void payerRefuseDoublePaiement() {
        Reservation reservation = reservation(9L, passager, StatutReservation.CONFIRMEE);
        when(reservationRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(reservation));
        when(paiementRepository.existsByReservationIdAndStatut(9L, StatutPaiement.PAYE))
                .thenReturn(true);

        assertThrows(BusinessRuleException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));
        verify(paiementRepository, never()).save(any(Paiement.class));
    }

    @Test
    void payerRefuseReservationDUnAutrePassager() {
        Reservation reservation = reservation(9L, passenger(6L), StatutReservation.CONFIRMEE);
        when(reservationRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(reservation));

        assertThrows(ForbiddenActionException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));
        verify(paiementRepository, never()).save(any(Paiement.class));
    }


}
