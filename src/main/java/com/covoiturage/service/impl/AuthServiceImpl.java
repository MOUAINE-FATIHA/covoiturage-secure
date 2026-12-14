package com.covoiturage.service.impl;

import com.covoiturage.dto.*;
import com.covoiturage.entity.Conducteur;
import com.covoiturage.entity.Passager;
import com.covoiturage.entity.RefreshToken;
import com.covoiturage.entity.Utilisateur;
import com.covoiturage.enums.Role;
import com.covoiturage.exception.DuplicateResourceException;
import com.covoiturage.exception.UnauthorizedException;
import com.covoiturage.repository.ConducteurRepository;
import com.covoiturage.repository.PassagerRepository;
import com.covoiturage.repository.RefreshTokenRepository;
import com.covoiturage.repository.UtilisateurRepository;
import com.covoiturage.security.AuthenticatedUser;
import com.covoiturage.security.JwtService;
import com.covoiturage.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UtilisateurRepository utilisateurRepository;
    private final ConducteurRepository conducteurRepository;
    private final PassagerRepository passagerRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Override
    @Transactional
    public AuthResponse registerConducteur(RegisterConducteurRequest request) {
        String email = normalizeEmail(request.email());
        ensureEmailAvailable(email);

        if (conducteurRepository.existsByNumeroPermis(request.numeroPermis())) {
            throw new DuplicateResourceException("Ce numéro de permis existe déjà.");
        }

        Utilisateur utilisateur = Utilisateur.builder()
                .email(email)
                .motDePasse(passwordEncoder.encode(request.motDePasse()))
                .role(Role.CONDUCTEUR)
                .actif(true)
                .build();
        utilisateurRepository.save(utilisateur);

        Conducteur conducteur = new Conducteur();
        conducteur.setNom(request.nom());
        conducteur.setPrenom(request.prenom());
        conducteur.setEmail(email);
        conducteur.setTelephone(request.telephone());
        conducteur.setNumeroPermis(request.numeroPermis());
        conducteur.setUtilisateur(utilisateur);
        utilisateur.setConducteur(conducteur);
        conducteurRepository.save(conducteur);

        log.info("Inscription conducteur réussie pour {}", email);
        return new AuthResponse("Inscription conducteur réussie", email, Role.CONDUCTEUR.name());
    }

    @Override
    @Transactional
    public AuthResponse registerPassager(RegisterPassagerRequest request) {
        String email = normalizeEmail(request.email());
        ensureEmailAvailable(email);

        Utilisateur utilisateur = Utilisateur.builder()
                .email(email)
                .motDePasse(passwordEncoder.encode(request.motDePasse()))
                .role(Role.PASSAGER)
                .actif(true)
                .build();
        utilisateurRepository.save(utilisateur);

        Passager passager = new Passager();
        passager.setNom(request.nom());
        passager.setPrenom(request.prenom());
        passager.setEmail(email);
        passager.setTelephone(request.telephone());
        passager.setUtilisateur(utilisateur);
        utilisateur.setPassager(passager);
        passagerRepository.save(passager);

        log.info("Inscription passager réussie pour {}", email);
        return new AuthResponse("Inscription passager réussie", email, Role.PASSAGER.name());
    }

    @Override
    @Transactional
    public AuthTokenResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.motDePasse())
            );
            AuthenticatedUser user = (AuthenticatedUser) authentication.getPrincipal();
            Utilisateur utilisateur = utilisateurRepository.findById(user.id())
                    .orElseThrow(() -> new UnauthorizedException("Identifiants invalides"));

            AuthTokenResponse tokens = issueTokens(utilisateur);
            log.info("Login réussi pour utilisateurId={} role={}", utilisateur.getId(), utilisateur.getRole());
            return tokens;
        } catch (DisabledException e) {
            log.warn("Login refusé (utilisateur désactivé): {}", email);
            throw new UnauthorizedException("Utilisateur désactivé");
        } catch (BadCredentialsException e) {
            log.warn("Login échoué (mauvais identifiants): {}", email);
            throw new UnauthorizedException("Identifiants invalides");
        }
    }

    @Override
    @Transactional
    public AuthTokenResponse refresh(RefreshTokenRequest request) {
        String hash = jwtService.hashToken(request.refreshToken());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("Refresh token invalide ou expiré"));

        if (stored.isRevoked() || stored.getExpiresAt().isBefore(Instant.now())) {
            log.warn("Refresh token refusé (révoqué/expiré) utilisateurId={}", stored.getUtilisateur().getId());
            throw new UnauthorizedException("Refresh token invalide ou expiré");
        }

        Utilisateur utilisateur = stored.getUtilisateur();
        if (!utilisateur.isActif()) {
            throw new UnauthorizedException("Utilisateur désactivé");
        }

        // Rotation: revoke old token
        stored.setRevoked(true);
        refreshTokenRepository.save(stored);

        AuthTokenResponse tokens = issueTokens(utilisateur);
        log.info("Refresh token réussi (rotation) pour utilisateurId={}", utilisateur.getId());
        return tokens;
    }

    @Override
    @Transactional
    public void logout(RefreshTokenRequest request) {
        String hash = jwtService.hashToken(request.refreshToken());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("Refresh token invalide ou expiré"));

        if (!stored.isRevoked()) {
            stored.setRevoked(true);
            refreshTokenRepository.save(stored);
        }
        log.info("Logout: refresh token révoqué pour utilisateurId={}", stored.getUtilisateur().getId());
    }

    private AuthTokenResponse issueTokens(Utilisateur utilisateur) {
        AuthenticatedUser principal = new AuthenticatedUser(
                utilisateur.getId(),
                utilisateur.getEmail(),
                utilisateur.getMotDePasse(),
                utilisateur.getRole(),
                utilisateur.isActif()
        );
        String accessToken = jwtService.generateAccessToken(principal);

        String rawRefreshToken = jwtService.generateRefreshTokenValue();
        RefreshToken refreshToken = RefreshToken.builder()
                .tokenHash(jwtService.hashToken(rawRefreshToken))
                .utilisateur(utilisateur)
                .expiresAt(jwtService.refreshExpiryInstant())
                .revoked(false)
                .createdAt(Instant.now())
                .build();
        refreshTokenRepository.save(refreshToken);

        return new AuthTokenResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtService.getAccessExpirationMs(),
                utilisateur.getEmail(),
                utilisateur.getRole().name()
        );
    }

    private void ensureEmailAvailable(String email) {
        if (utilisateurRepository.existsByEmail(email)
                || conducteurRepository.existsByEmailIgnoreCase(email)
                || passagerRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Cet email est déjà utilisé.");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
