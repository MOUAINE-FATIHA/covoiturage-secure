
package com.covoiturage.dto;

public record AuthResponse(
        String message,
        String email,
        String role
) {}
