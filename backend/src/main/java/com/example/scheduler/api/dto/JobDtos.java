package com.example.scheduler.api.dto;

import com.example.scheduler.domain.enums.ExecutionStatus;
import com.example.scheduler.domain.enums.JobStatus;
import com.example.scheduler.domain.enums.JobType;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class JobDtos {
    private JobDtos() {
    }

    public record CreateJobRequest(
            @NotNull UUID queueId,
            @NotNull JobType type,
            Map<String, Object> payload,
            int priority,
            @Size(max = 160) String idempotencyKey,
            @FutureOrPresent OffsetDateTime scheduledAt,
            @Min(0) Long delaySeconds,
            @Size(max = 120) String cronExpression
    ) {
    }

    public record BatchJobRequest(
            @NotNull UUID queueId,
            @NotEmpty List<Map<String, Object>> payloads,
            int priority
    ) {
    }

    public record JobResponse(
            UUID id,
            UUID queueId,
            UUID batchId,
            JobType type,
            JobStatus status,
            Map<String, Object> payload,
            int priority,
            String idempotencyKey,
            String cronExpression,
            OffsetDateTime scheduledAt,
            OffsetDateTime availableAt,
            UUID lockedBy,
            int attemptCount,
            int maxAttempts,
            String lastError,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    public record BatchJobResponse(UUID batchId, List<JobResponse> jobs) {
    }

    public record JobExecutionResponse(
            UUID id,
            UUID jobId,
            UUID workerId,
            int attemptNumber,
            ExecutionStatus status,
            OffsetDateTime startedAt,
            OffsetDateTime finishedAt,
            Long durationMs,
            Map<String, Object> resultPayload,
            String errorMessage,
            String errorType
    ) {
    }

    public record JobLogResponse(
            UUID id,
            UUID jobId,
            UUID executionId,
            String level,
            String message,
            Map<String, Object> metadata,
            OffsetDateTime createdAt
    ) {
    }

    public record RetryJobResponse(JobResponse job) {
    }

    public record DeadLetterResponse(
            UUID id,
            UUID jobId,
            UUID queueId,
            UUID failedExecutionId,
            String reason,
            Map<String, Object> payload,
            OffsetDateTime failedAt,
            int retryCount,
            OffsetDateTime replayedAt,
            UUID replayedJobId
    ) {
    }
}
