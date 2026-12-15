package com.covoiturage.paiement.service.impl;

import com.covoiturage.dto.PaiementRequest;
import com.covoiturage.dto.PaiementResponse;
import com.covoiturage.entity.Passager;
import com.covoiturage.entity.Reservation;
import com.covoiturage.enums.Role;
import com.covoiturage.enums.StatutReservation;
import com.covoiturage.exception.BusinessRuleException;
import com.covoiturage.exception.ForbiddenActionException;
import com.covoiturage.exception.ResourceNotFoundException;
import com.covoiturage.paiement.entity.Paiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import com.covoiturage.paiement.repository.PaiementRepository;
import com.covoiturage.repository.PassagerRepository;
import com.covoiturage.repository.ReservationRepository;
import com.covoiturage.security.AuthenticatedUser;
import com.covoiturage.security.SecurityUtils;
import com.covoiturage.paiement.service.PaiementService;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@Transactional
public class PaiementServiceImpl implements PaiementService {
    private final PaiementRepository paiementRepository;
    private final ReservationRepository reservationRepository;
    private final PassagerRepository passagerRepository;

    public PaiementServiceImpl(
            PaiementRepository paiementRepository,
            ReservationRepository reservationRepository,
            PassagerRepository passagerRepository
    ) {
        this.paiementRepository = paiementRepository;
        this.reservationRepository = reservationRepository;
        this.passagerRepository = passagerRepository;
    }

    @Override
    public PaiementResponse payer(PaiementRequest request) {
        Passager passager = currentPassager();
        Reservation reservation = reservationRepository.findByIdForUpdate(request.reservationId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        verifyOwner(reservation, passager);

        if (reservation.getStatut() != StatutReservation.CONFIRMEE) {
            throw new BusinessRuleException("Only a confirmed reservation can be paid");
        }
        if (paiementRepository.existsByReservationIdAndStatut(
                reservation.getId(), StatutPaiement.PAYE)) {
            throw new BusinessRuleException("Reservation has already been paid");
        }

        Paiement paiement = new Paiement(
                reservation.getId(),
                reservation.getMontantTotal(),
                request.mode()
        );
        return toResponse(paiementRepository.save(paiement));
    }

    @Override
    public PaiementResponse rembourser(Long reservationId) {
        Passager passager = currentPassager();
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        verifyOwner(reservation, passager);

        if (reservation.getStatut() != StatutReservation.ANNULEE) {
            throw new BusinessRuleException("Only a cancelled reservation can be refunded");
        }

        Paiement paiement = paiementRepository
                .findByReservationIdAndStatut(reservationId, StatutPaiement.PAYE)
                .orElseThrow(() -> new BusinessRuleException("No paid payment exists for this reservation"));
        paiement.rembourser();
        return toResponse(paiement);
    }

    @Override
    @Transactional(readOnly = true)
    public PaiementResponse trouver(Long id) {
        Passager passager = currentPassager();
        Paiement paiement = paiementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable"));
        Reservation reservation = reservationRepository.findById(paiement.getReservationId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        verifyOwner(reservation, passager);
        return toResponse(paiement);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaiementResponse> mesPaiements(Pageable pageable) {
        Passager passager = currentPassager();
        List<Long> reservationIds = reservationRepository.findByPassager_Id(passager.getId())
                .stream().map(Reservation::getId).toList();
        if (reservationIds.isEmpty()) {
            return Page.empty(pageable);
        }
        return paiementRepository.findByReservationIdIn(reservationIds, pageable).map(this::toResponse);
    }

    @Override
    public PaiementResponse rembourserPaiement(Long id) {
        Passager passager = currentPassager();
        Long reservationId = paiementRepository.findReservationIdById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable"));
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        verifyOwner(reservation, passager);
        if (reservation.getStatut() != StatutReservation.ANNULEE) {
            throw new BusinessRuleException("Only a cancelled reservation can be refunded");
        }
        Paiement paiement = paiementRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable"));
        paiement.rembourser();
        return toResponse(paiement);
    }

    private Passager currentPassager() {
        AuthenticatedUser user = SecurityUtils.currentUser();
        if (user.role() != Role.PASSAGER) {
            throw new ForbiddenActionException("Seul le passager peut effectuer cette action");
        }
        return passagerRepository.findByUtilisateur_Id(user.id())
                .orElseThrow(() -> new ForbiddenActionException("Profil passager introuvable pour cet utilisateur"));
    }

    private void verifyOwner(Reservation reservation, Passager passager) {
        if (!reservation.getPassager().getId().equals(passager.getId())) {
            throw new ForbiddenActionException("Vous ne pouvez gérer que vos propres réservations");
        }
    }

    private PaiementResponse toResponse(Paiement paiement) {
        return new PaiementResponse(
                paiement.getId(),
                paiement.getReservationId(),
                paiement.getMontant(),
                paiement.getMode(),
                paiement.getStatut(),
                paiement.getDatePaiement(),
                paiement.getDateRemboursement()
        );
    }
}
