package com.covoiturage.repository;

import com.covoiturage.entity.RefreshToken;
import com.covoiturage.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);
    void deleteAllByUtilisateur(Utilisateur utilisateur);
}
