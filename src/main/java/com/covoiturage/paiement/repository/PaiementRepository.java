package com.covoiturage.paiement.repository;

import com.covoiturage.paiement.entity.Paiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.Optional;



public interface PaiementRepository extends JpaRepository<Paiement, Long> {
    boolean existsByReservationIdAndStatut(Long reservationId, StatutPaiement statut);
    Optional<Paiement> findByReservationIdAndStatut(Long reservationId, StatutPaiement statut);
    Page<Paiement> findByReservationIdIn(Collection<Long> reservationIds, Pageable pageable);
}
