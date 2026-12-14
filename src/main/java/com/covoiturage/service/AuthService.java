package com.covoiturage.service;

import com.covoiturage.dto.*;

public interface AuthService {
    AuthResponse registerConducteur(RegisterConducteurRequest request);
    AuthResponse registerPassager(RegisterPassagerRequest request);
    AuthTokenResponse login(LoginRequest request);
    AuthTokenResponse refresh(RefreshTokenRequest request);
    void logout(RefreshTokenRequest request);
}
