package com.covoiturage.exception;

import java.time.LocalDateTime;

public record ApiError(
        LocalDateTime timestamp,
        int code,
        String type,
        String message,
        String chemin
) {}
