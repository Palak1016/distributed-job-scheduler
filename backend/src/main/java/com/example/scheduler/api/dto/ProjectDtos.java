package com.example.scheduler.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.UUID;

public final class ProjectDtos {
    private ProjectDtos() {
    }

    public record CreateProjectRequest(
            @NotNull UUID organizationId,
            @NotBlank @Size(max = 160) String name,
            @NotBlank @Pattern(regexp = "^[a-zA-Z0-9_-]{2,80}$") String key,
            @Size(max = 1000) String description
    ) {
    }

    public record ProjectResponse(
            UUID id,
            UUID organizationId,
            String name,
            String key,
            String description,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
