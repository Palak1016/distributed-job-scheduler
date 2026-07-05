package com.example.scheduler.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record RegisterRequest(
            @Email @NotBlank String email,
            @NotBlank @Size(min = 2, max = 160) String displayName,
            @NotBlank @Size(min = 8, max = 120) String password,
            @Size(max = 160) String organizationName
    ) {
    }

    public record LoginRequest(
            @Email @NotBlank String email,
            @NotBlank String password
    ) {
    }

    public record AuthResponse(String token, UserResponse user, List<OrganizationResponse> organizations) {
    }

    public record UserResponse(UUID id, String email, String displayName) {
    }

    public record OrganizationResponse(UUID id, String name, String slug, String role) {
    }
}
