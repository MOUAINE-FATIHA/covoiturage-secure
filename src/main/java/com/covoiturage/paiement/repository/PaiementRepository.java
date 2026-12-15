package com.covoiturage.paiement.repository;

import com.covoiturage.paiement.entity.Paiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;



public interface PaiementRepository extends JpaRepository<Paiement, Long> {
    @Query("SELECT p.reservationId FROM Paiement p WHERE p.id = :id")
    Optional<Long> findReservationIdById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Paiement p WHERE p.id = :id")
    Optional<Paiement> findByIdForUpdate(@Param("id") Long id);
    boolean existsByReservationIdAndStatut(Long reservationId, StatutPaiement statut);
    Optional<Paiement> findByReservationIdAndStatut(Long reservationId, StatutPaiement statut);
    Page<Paiement> findByReservationIdIn(Collection<Long> reservationIds, Pageable pageable);
}
