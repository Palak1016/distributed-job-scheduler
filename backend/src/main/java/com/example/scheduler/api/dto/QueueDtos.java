package com.example.scheduler.api.dto;

import com.example.scheduler.domain.enums.QueueStatus;
import com.example.scheduler.domain.enums.RetryStrategy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class QueueDtos {
    private QueueDtos() {
    }

    public record RetryPolicyRequest(
            @NotBlank @Size(max = 160) String name,
            @NotNull RetryStrategy strategy,
            @Min(1) int maxAttempts,
            @Min(0) int initialDelaySeconds,
            @Min(0) int maxDelaySeconds,
            @DecimalMin("1.0") BigDecimal multiplier
    ) {
    }

    public record CreateQueueRequest(
            @NotNull UUID projectId,
            @NotBlank @Size(max = 160) String name,
            @Size(max = 1000) String description,
            int priority,
            @Min(1) int concurrencyLimit,
            @Valid @NotNull RetryPolicyRequest retryPolicy
    ) {
    }

    public record UpdateQueueRequest(
            @Size(max = 1000) String description,
            Integer priority,
            @Min(1) Integer concurrencyLimit,
            QueueStatus status,
            @Valid RetryPolicyRequest retryPolicy
    ) {
    }

    public record RetryPolicyResponse(
            UUID id,
            String name,
            RetryStrategy strategy,
            int maxAttempts,
            int initialDelaySeconds,
            int maxDelaySeconds,
            BigDecimal multiplier
    ) {
    }

    public record QueueResponse(
            UUID id,
            UUID projectId,
            String name,
            String description,
            int priority,
            int concurrencyLimit,
            QueueStatus status,
            RetryPolicyResponse retryPolicy,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    public record QueueStatsResponse(
            UUID queueId,
            long queued,
            long scheduled,
            long running,
            long completed,
            long failed,
            long deadLettered,
            long cancelled
    ) {
    }
}
