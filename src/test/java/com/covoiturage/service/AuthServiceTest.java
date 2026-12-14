package com.covoiturage.service;

import com.covoiturage.dto.AuthResponse;
import com.covoiturage.dto.RegisterConducteurRequest;
import com.covoiturage.dto.RegisterPassagerRequest;
import com.covoiturage.entity.Conducteur;
import com.covoiturage.entity.Passager;
import com.covoiturage.entity.Utilisateur;
import com.covoiturage.enums.Role;
import com.covoiturage.exception.DuplicateResourceException;
import com.covoiturage.repository.ConducteurRepository;
import com.covoiturage.repository.PassagerRepository;
import com.covoiturage.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.covoiturage.service.impl.AuthServiceImpl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UtilisateurRepository utilisateurRepository;
    @Mock ConducteurRepository conducteurRepository;
    @Mock PassagerRepository passagerRepository;
    @Mock PasswordEncoder passwordEncoder;
    @InjectMocks AuthServiceImpl authService;

    @Test
    void registersDriverWithEncodedPasswordAndLinkedProfile() {
        var request = new RegisterConducteurRequest(
                "Amina", "Idrissi", " Amina@Example.com ", "0600000000", "P-123", "secret123");
        when(utilisateurRepository.existsByEmail("amina@example.com")).thenReturn(false);
        when(conducteurRepository.existsByEmailIgnoreCase("amina@example.com")).thenReturn(false);
        when(passagerRepository.existsByEmailIgnoreCase("amina@example.com")).thenReturn(false);
        when(conducteurRepository.existsByNumeroPermis("P-123")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("$2a$hashed-value");

        AuthResponse result = authService.registerConducteur(request);

        ArgumentCaptor<Utilisateur> userCaptor = ArgumentCaptor.forClass(Utilisateur.class);
        ArgumentCaptor<Conducteur> profileCaptor = ArgumentCaptor.forClass(Conducteur.class);
        verify(utilisateurRepository).save(userCaptor.capture());
        verify(conducteurRepository).save(profileCaptor.capture());
        Utilisateur user = userCaptor.getValue();
        Conducteur profile = profileCaptor.getValue();
        assertEquals("amina@example.com", user.getEmail());
        assertEquals("$2a$hashed-value", user.getMotDePasse());
        assertEquals(Role.CONDUCTEUR, user.getRole());
        assertSame(user, profile.getUtilisateur());
        assertSame(profile, user.getConducteur());
        assertEquals("amina@example.com", result.email());
        assertFalse(result.toString().contains("secret123"));
        verify(passwordEncoder).encode("secret123");
    }

    @Test
    void registersPassengerAndAssignsRoleOnServer() {
        var request = new RegisterPassagerRequest(
                "Youssef", "Amrani", "youssef@example.com", null, "password8");
        when(utilisateurRepository.existsByEmail(request.email())).thenReturn(false);
        when(conducteurRepository.existsByEmailIgnoreCase(request.email())).thenReturn(false);
        when(passagerRepository.existsByEmailIgnoreCase(request.email())).thenReturn(false);
        when(passwordEncoder.encode(request.motDePasse())).thenReturn("bcrypt-hash");

        authService.registerPassager(request);

        ArgumentCaptor<Utilisateur> userCaptor = ArgumentCaptor.forClass(Utilisateur.class);
        ArgumentCaptor<Passager> profileCaptor = ArgumentCaptor.forClass(Passager.class);
        verify(utilisateurRepository).save(userCaptor.capture());
        verify(passagerRepository).save(profileCaptor.capture());
        assertEquals(Role.PASSAGER, userCaptor.getValue().getRole());
        assertEquals("bcrypt-hash", userCaptor.getValue().getMotDePasse());
        assertSame(userCaptor.getValue(), profileCaptor.getValue().getUtilisateur());
    }

    @Test
    void rejectsEmailAlreadyUsedByOtherProfileType() {
        var request = new RegisterPassagerRequest(
                "Youssef", "Amrani", "taken@example.com", null, "password8");
        when(utilisateurRepository.existsByEmail(request.email())).thenReturn(false);
        when(conducteurRepository.existsByEmailIgnoreCase(request.email())).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.registerPassager(request));
        verify(passagerRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }
}
