package com.covoiturage.paiement.entity;

import com.covoiturage.exception.BusinessRuleException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import com.covoiturage.paiement.enums.ModePaiement;
import com.covoiturage.paiement.enums.StatutPaiement;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name="paiements")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Paiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "reservation_id", nullable = false, updatable = false)
    private Long reservationId;
    @Column(nullable = false, updatable = false, precision = 10, scale = 2)
    private BigDecimal montant;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private ModePaiement mode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutPaiement statut;
    @Column(name = "date_paiement", nullable = false, updatable = false)
    private LocalDateTime datePaiement;
    @Column(name = "date_remboursement")
    private LocalDateTime dateRemboursement;

    public Paiement(Long reservationId, BigDecimal montant, ModePaiement mode) {
        this.reservationId = Objects.requireNonNull(reservationId, "reservationId");
        this.montant = Objects.requireNonNull(montant, "montant")
                .setScale(2, RoundingMode.HALF_UP);
        this.mode = Objects.requireNonNull(mode, "mode");
        this.statut = StatutPaiement.PAYE;
        this.datePaiement = LocalDateTime.now();
    }
    public void rembourser() {
        if (statut != StatutPaiement.PAYE) {
            throw new BusinessRuleException("Only a paid payment can be refunded");
        }
        statut = StatutPaiement.REMBOURSE;
        dateRemboursement = LocalDateTime.now();
    }
}
