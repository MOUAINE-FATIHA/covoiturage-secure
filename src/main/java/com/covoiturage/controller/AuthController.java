package com.covoiturage.controller;

import com.covoiturage.dto.*;
import com.covoiturage.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register/conducteur")
    public ResponseEntity<AuthResponse> registerConducteur(@Valid @RequestBody RegisterConducteurRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerConducteur(request));
    }

    @PostMapping("/register/passager")
    public ResponseEntity<AuthResponse> registerPassager(@Valid @RequestBody RegisterPassagerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerPassager(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthTokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthTokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request);
        return ResponseEntity.noContent().build();
    }
}
