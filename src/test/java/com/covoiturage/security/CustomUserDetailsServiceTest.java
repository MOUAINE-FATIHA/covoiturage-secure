package com.covoiturage.security;

import com.covoiturage.entity.Utilisateur;
import com.covoiturage.enums.Role;
import com.covoiturage.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @InjectMocks
    private CustomUserDetailsService service;

    @Test
    void loadsUserDetailsWithEmailPasswordAndRole() {
        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setEmail("passager@example.com");
        utilisateur.setMotDePasse("encoded-password");
        utilisateur.setRole(Role.PASSAGER);
        when(utilisateurRepository.findByEmail("passager@example.com"))
                .thenReturn(Optional.of(utilisateur));

        UserDetails details = service.loadUserByUsername("passager@example.com");

        assertEquals("passager@example.com", details.getUsername());
        assertEquals("encoded-password", details.getPassword());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_PASSAGER")));
        verify(utilisateurRepository).findByEmail("passager@example.com");
    }

    @Test
    void throwsWhenEmailDoesNotExist() {
        when(utilisateurRepository.findByEmail("missing@example.com"))
                .thenReturn(Optional.empty());

        UsernameNotFoundException exception = assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername("missing@example.com"));

        assertTrue(exception.getMessage().contains("missing@example.com"));
    }
}
