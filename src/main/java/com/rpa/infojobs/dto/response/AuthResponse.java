package com.rpa.infojobs.dto.response;

import java.util.UUID;

public record AuthResponse(
        String token,
        String tokenType,
        UUID id,
        String email,
        String name,
        String role,
        long expiresIn
) {
}
