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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaiementServiceImplTest {
    @Mock PaiementRepository paiementRepository;
    @Mock ReservationRepository reservationRepository;
    @Mock PassagerRepository passagerRepository;
    @InjectMocks
    PaiementServiceImpl service;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Role role, Passager passenger) {
        AuthenticatedUser user = new AuthenticatedUser(100L, "user@test.com", "pwd", role, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        if (passenger != null) {
            when(passagerRepository.findByUtilisateur_Id(100L)).thenReturn(Optional.of(passenger));
        }
    }

    private Passager passenger(long id) {
        Passager passenger = new Passager();
        passenger.setId(id);
        return passenger;
    }

    private Reservation reservation(long id, Passager passenger, StatutReservation status) {
        Reservation reservation = new Reservation();
        reservation.setId(id);
        reservation.setPassager(passenger);
        reservation.setStatut(status);
        reservation.setMontantTotal(new BigDecimal("84.75"));
        return reservation;
    }

    @Test
    void paymentUsesReservationAmount() {
        Passager passenger = passenger(5L);
        Reservation reservation = reservation(9L, passenger, StatutReservation.CONFIRMEE);
        authenticateAs(Role.PASSAGER, passenger);
        when(reservationRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(reservation));
        when(paiementRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.payer(new PaiementRequest(9L, ModePaiement.CARTE));

        assertEquals(new BigDecimal("84.75"), response.montant());
        assertEquals(StatutPaiement.PAYE, response.statut());
        verify(paiementRepository).save(argThat(paiement ->
                paiement.getMontant().equals(new BigDecimal("84.75"))));
    }

    @Test
    void rejectsPaymentForUnconfirmedOrAlreadyPaidReservation() {
        Passager passenger = passenger(5L);
        authenticateAs(Role.PASSAGER, passenger);
        Reservation cancelled = reservation(9L, passenger, StatutReservation.ANNULEE);
        when(reservationRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(cancelled));
        assertThrows(BusinessRuleException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));

        Reservation confirmed = reservation(10L, passenger, StatutReservation.CONFIRMEE);
        when(reservationRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(confirmed));
        when(paiementRepository.existsByReservationIdAndStatut(10L, StatutPaiement.PAYE)).thenReturn(true);
        assertThrows(BusinessRuleException.class,
                () -> service.payer(new PaiementRequest(10L, ModePaiement.CARTE)));
        verify(paiementRepository, never()).save(any());
    }

    @Test
    void rejectsDriverAndAnotherPassengersPayment() {
        authenticateAs(Role.CONDUCTEUR, null);
        assertThrows(ForbiddenActionException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));
        verifyNoInteractions(reservationRepository, paiementRepository);

        SecurityContextHolder.clearContext();
        Passager current = passenger(5L);
        authenticateAs(Role.PASSAGER, current);
        when(reservationRepository.findByIdForUpdate(9L))
                .thenReturn(Optional.of(reservation(9L, passenger(6L), StatutReservation.CONFIRMEE)));
        assertThrows(ForbiddenActionException.class,
                () -> service.payer(new PaiementRequest(9L, ModePaiement.CARTE)));
        verifyNoInteractions(paiementRepository);
    }

    @Test
    void refundsOnlyPaidPaymentForCancelledReservation() {
        Passager passenger = passenger(5L);
        Reservation reservation = reservation(9L, passenger, StatutReservation.ANNULEE);
        Paiement payment = new Paiement(9L, new BigDecimal("84.75"), ModePaiement.CARTE);
        authenticateAs(Role.PASSAGER, passenger);
        when(reservationRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(reservation));
        when(paiementRepository.findByReservationIdAndStatut(9L, StatutPaiement.PAYE))
                .thenReturn(Optional.of(payment));

        var response = service.rembourser(9L);

        assertEquals(StatutPaiement.REMBOURSE, response.statut());
        assertNotNull(response.dateRemboursement());
    }

    @Test
    void rejectsRefundWhenReservationIsNotCancelledOrPaymentIsNotPaid() {
        Passager passenger = passenger(5L);
        authenticateAs(Role.PASSAGER, passenger);
        when(reservationRepository.findByIdForUpdate(9L))
                .thenReturn(Optional.of(reservation(9L, passenger, StatutReservation.CONFIRMEE)));
        assertThrows(BusinessRuleException.class, () -> service.rembourser(9L));

        when(reservationRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(reservation(10L, passenger, StatutReservation.ANNULEE)));
        when(paiementRepository.findByReservationIdAndStatut(10L, StatutPaiement.PAYE))
                .thenReturn(Optional.empty());
        assertThrows(BusinessRuleException.class, () -> service.rembourser(10L));
    }

    @Test
    void refusesToReadAnotherPassengersPayment() {
        Passager current = passenger(5L);
        authenticateAs(Role.PASSAGER, current);
        Paiement payment = new Paiement(9L, new BigDecimal("84.75"), ModePaiement.CARTE);
        when(paiementRepository.findById(20L)).thenReturn(Optional.of(payment));
        when(reservationRepository.findById(9L))
                .thenReturn(Optional.of(reservation(9L, passenger(6L), StatutReservation.CONFIRMEE)));

        assertThrows(ForbiddenActionException.class, () -> service.trouver(20L));
    }

    @Test
    void returnsEmptyPageWhenPassengerHasNoReservations() {
        Passager current = passenger(5L);
        authenticateAs(Role.PASSAGER, current);
        when(reservationRepository.findByPassager_Id(5L)).thenReturn(List.of());

        assertTrue(service.mesPaiements(PageRequest.of(0, 10)).isEmpty());
        verifyNoInteractions(paiementRepository);
    }

    @Test
    void refundsOnlyThePaymentRequested() {
        Passager current = passenger(5L);
        authenticateAs(Role.PASSAGER, current);
        Paiement payment = new Paiement(9L, new BigDecimal("84.75"), ModePaiement.CARTE);
        payment.rembourser();
        when(paiementRepository.findReservationIdById(20L)).thenReturn(Optional.of(9L));
        when(reservationRepository.findByIdForUpdate(9L))
                .thenReturn(Optional.of(reservation(9L, current, StatutReservation.ANNULEE)));
        when(paiementRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(payment));

        assertThrows(BusinessRuleException.class, () -> service.rembourserPaiement(20L));
        verify(paiementRepository, never()).findByReservationIdAndStatut(any(), any());
    }
}
