package com.covoiturage.paiement.repository;

import com.covoiturage.paiement.entity.Paiement;
import com.covoiturage.paiement.enums.ModePaiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PaiementRepositoryTest {
    private static final long RESERVATION_1 = 900_001L;
    private static final long RESERVATION_2 = 900_002L;
    @Autowired PaiementRepository repository;
    @Autowired EntityManager entityManager;
    private Paiement paiement(long reservationId, String montant) {
        return new Paiement(reservationId, new BigDecimal(montant), ModePaiement.CARTE);
    }
    @Test
    void enregistreUnPaiementPayeAvecDeuxDecimales() {
        Paiement saved = repository.saveAndFlush(paiement(RESERVATION_1, "50"));
        entityManager.clear();
        Paiement found = repository.findById(saved.getId()).orElseThrow();
        assertEquals(new BigDecimal("50.00"), found.getMontant());
        assertEquals(StatutPaiement.PAYE, found.getStatut());
        assertEquals(ModePaiement.CARTE, found.getMode());
        assertNotNull(found.getDatePaiement());
        assertNull(found.getDateRemboursement());
    }
    @Test
    void verifieExistenceDUnPaiementPayeParReservation() {
        repository.saveAndFlush(paiement(RESERVATION_1, "50.00"));
        assertTrue(repository.existsByReservationIdAndStatut(RESERVATION_1, StatutPaiement.PAYE));
        assertFalse(repository.existsByReservationIdAndStatut(RESERVATION_1, StatutPaiement.REMBOURSE));
        assertFalse(repository.existsByReservationIdAndStatut(RESERVATION_2, StatutPaiement.PAYE));
    }
    @Test
    void retrouveLIdentifiantDeReservationDUnPaiement() {
        Paiement saved = repository.saveAndFlush(paiement(RESERVATION_1, "50.00"));
        assertEquals(RESERVATION_1, repository.findReservationIdById(saved.getId()).orElseThrow());
        assertTrue(repository.findReservationIdById(-1L).isEmpty());
    }
    @Test
    void chargeUnPaiementAvecVerrouPourLeRemboursement() {
        Paiement saved = repository.saveAndFlush(paiement(RESERVATION_1, "160.00"));
        Paiement locked = repository.findByIdForUpdate(saved.getId()).orElseThrow();
        assertEquals(saved.getId(), locked.getId());
        assertTrue(repository.findByIdForUpdate(-1L).isEmpty());
    }

    @Test
    void listeSeulementLesPaiementsDesReservationsDemandees() {
        repository.save(paiement(RESERVATION_1, "50.00"));
        repository.save(paiement(RESERVATION_2, "160.00"));
        repository.flush();
        var page = repository.findByReservationIdIn(List.of(RESERVATION_2), PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
        assertEquals(RESERVATION_2, page.getContent().get(0).getReservationId());
    }

    @Test
    void paginePaiementsDesReservationsDemandees() {
        repository.save(paiement(RESERVATION_1, "50.00"));
        repository.save(paiement(RESERVATION_2, "160.00"));
        repository.flush();
        var page = repository.findByReservationIdIn(List.of(RESERVATION_1, RESERVATION_2), PageRequest.of(0, 1));
        assertEquals(2, page.getTotalElements());
        assertEquals(2, page.getTotalPages());
        assertEquals(1, page.getContent().size());
    }
    @Test
    void persisteLeRemboursement() {
        Paiement saved = repository.saveAndFlush(paiement(RESERVATION_1, "160.00"));
        saved.rembourser();
        repository.flush();
        entityManager.clear();
        Paiement found = repository.findById(saved.getId()).orElseThrow();
        assertEquals(StatutPaiement.REMBOURSE, found.getStatut());
        assertNotNull(found.getDateRemboursement());
        assertFalse(repository.existsByReservationIdAndStatut(RESERVATION_1, StatutPaiement.PAYE));
        assertTrue(repository.existsByReservationIdAndStatut(RESERVATION_1, StatutPaiement.REMBOURSE));
    }
    @Test
    void refuseDeuxPaiementsPayePourLaMemeReservation() {
        repository.saveAndFlush(paiement(RESERVATION_1, "50.00"));
        assertThrows(DataIntegrityViolationException.class,
                () -> repository.saveAndFlush(paiement(RESERVATION_1, "50.00")));
    }

    @Test
    void laTablePaiementsNeContientAucuneColonneDeCarte() {
        @SuppressWarnings("unchecked")
        List<Object> colonnes = entityManager
                .createNativeQuery("select column_name from information_schema.columns where table_name = 'paiements'")
                .getResultList();
        assertFalse(colonnes.isEmpty());
        for (Object colonne : colonnes) {
            String nom = colonne.toString().toLowerCase();
            for (String interdit : List.of("carte", "card", "numero", "cvv", "cvc", "expir", "pan")) {
                assertFalse(nom.contains(interdit), "Colonne interdite : " + nom);
            }
        }
    }
}
