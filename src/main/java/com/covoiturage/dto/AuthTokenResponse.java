package com.covoiturage.dto;

public record AuthTokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInMs,
        String email,
        String role
) {}
