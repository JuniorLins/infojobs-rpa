package com.rpa.infojobs.dto.response;

import com.rpa.infojobs.model.User;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String name,
        String infojobsEmail,
        String role,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime lastLogin
) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getInfojobsEmail(),
                user.getRole().name(),
                user.isActive(),
                user.getCreatedAt(),
                user.getLastLogin()
        );
    }
}
