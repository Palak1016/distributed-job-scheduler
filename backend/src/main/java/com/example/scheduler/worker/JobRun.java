package com.example.scheduler.worker;

import com.example.scheduler.domain.enums.JobType;

import java.util.Map;
import java.util.UUID;

public record JobRun(
        UUID jobId,
        UUID executionId,
        JobType type,
        Map<String, Object> payload,
        int attemptNumber
) {
}
