package com.rpa.infojobs.dto.response;

import com.rpa.infojobs.model.User;

import java.time.LocalDateTime;
import java.util.UUID;

public record ProfileResponse(
        UUID id,
        String email,
        String name,
        String role,
        boolean active,
        String infojobsEmail,
        LocalDateTime createdAt,
        LocalDateTime lastLogin
) {

    public static ProfileResponse from(User user) {
        return new ProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getRole().name(),
                user.isActive(),
                user.getInfojobsEmail(),
                user.getCreatedAt(),
                user.getLastLogin()
        );
    }
}
