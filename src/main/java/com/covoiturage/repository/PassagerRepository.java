package com.covoiturage.repository;

import com.covoiturage.entity.Passager;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PassagerRepository extends JpaRepository<Passager, Long> {
    boolean existsByEmail(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<Passager> findByUtilisateur_Id(Long utilisateurId);
    Optional<Passager> findByUtilisateur_Email(String email);
    List<Passager> findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCaseOrEmailContainingIgnoreCase(
            String nom, String prenom, String email
    );
}
