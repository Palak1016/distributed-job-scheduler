package com.example.scheduler.api.dto;

import com.example.scheduler.domain.enums.WorkerStatus;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

public final class WorkerDtos {
    private WorkerDtos() {
    }

    public record WorkerResponse(
            UUID id,
            String name,
            String hostname,
            String processId,
            WorkerStatus status,
            int activeJobCount,
            int capacity,
            Map<String, Object> metadata,
            OffsetDateTime startedAt,
            OffsetDateTime lastHeartbeatAt
    ) {
    }
}
