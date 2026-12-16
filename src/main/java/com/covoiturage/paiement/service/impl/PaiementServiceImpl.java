package com.covoiturage.paiement.service.impl;

import com.covoiturage.dto.ReservationResponse;
import com.covoiturage.enums.Role;
import com.covoiturage.enums.StatutReservation;
import com.covoiturage.exception.BusinessRuleException;
import com.covoiturage.exception.ForbiddenActionException;
import com.covoiturage.exception.ResourceNotFoundException;
import com.covoiturage.paiement.dto.PaiementRequest;
import com.covoiturage.paiement.dto.PaiementResponse;
import com.covoiturage.paiement.entity.Paiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import com.covoiturage.paiement.mapper.PaiementMapper;
import com.covoiturage.paiement.repository.PaiementRepository;
import com.covoiturage.paiement.service.PaiementService;
import com.covoiturage.security.SecurityUtils;
import com.covoiturage.service.ReservationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class PaiementServiceImpl implements PaiementService {
    private static final Logger log = LoggerFactory.getLogger(PaiementServiceImpl.class);
    private final PaiementRepository paiementRepository;
    private final ReservationService reservationService;
    private final PaiementMapper mapper;
    public PaiementServiceImpl( PaiementRepository paiementRepository, ReservationService reservationService, PaiementMapper mapper) {
        this.paiementRepository = paiementRepository;
        this.reservationService = reservationService;
        this.mapper = mapper;
    }

    @Override
    public PaiementResponse payer(PaiementRequest request) {
        requirePassager();
        ReservationResponse reservation = reservationService.findById(request.reservationId());
        if (reservation.statut() != StatutReservation.CONFIRMEE) {
            throw new BusinessRuleException("Only a confirmed reservation can be paid");
        }
        if (paiementRepository.existsByReservationIdAndStatut(reservation.id(), StatutPaiement.PAYE)) {
            throw new BusinessRuleException("Reservation has already been paid");
        }

        Paiement saved;
        try {
            saved = paiementRepository.saveAndFlush(mapper.toEntity(request, reservation.montantTotal()));
        } catch (DataIntegrityViolationException ex) {
            // deux paiements simultanés : l'index unique partiel refuse le second
            throw new BusinessRuleException("la reservation est deja payee");
        }
        log.info("Payment {} created for reservation {} (mode {})",
                saved.getId(), saved.getReservationId(), saved.getMode());
        return mapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PaiementResponse trouver(Long id) {
        requirePassager();
        Paiement paiement = paiementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable"));
        reservationService.findById(paiement.getReservationId());
        return mapper.toResponse(paiement);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaiementResponse> mesPaiements(Pageable pageable) {
        requirePassager();
        // rema: findAll() ne retourne que les réservations du passager connecté
        List<Long> reservationIds = reservationService.findAll().stream()
                .map(ReservationResponse::id)
                .toList();
        if (reservationIds.isEmpty()) {
            return Page.empty(pageable);
        }
        return paiementRepository.findByReservationIdIn(reservationIds, pageable).map(mapper::toResponse);
    }

    @Override
    public PaiementResponse rembourserPaiement(Long id) {
        requirePassager();
        Long reservationId = paiementRepository.findReservationIdById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable"));
        ReservationResponse reservation = reservationService.findById(reservationId);
        if (reservation.statut() != StatutReservation.ANNULEE) {
            throw new BusinessRuleException("Only a cancelled reservation can be refunded");
        }
        Paiement paiement = paiementRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable"));
        paiement.rembourser();
        log.info("Payment {} refunded for reservation {}", paiement.getId(), paiement.getReservationId());
        return mapper.toResponse(paiement);
    }
    private void requirePassager() {
        if (SecurityUtils.currentUser().role() != Role.PASSAGER) {
            throw new ForbiddenActionException("Seul le passager peut effectuer cette action");
        }
    }
}