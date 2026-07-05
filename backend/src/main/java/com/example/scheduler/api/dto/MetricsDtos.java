package com.example.scheduler.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class MetricsDtos {
    private MetricsDtos() {
    }

    public record DashboardMetricsResponse(
            long projects,
            long queues,
            long jobs,
            long queuedJobs,
            long runningJobs,
            long completedJobs,
            long deadLetteredJobs,
            long onlineWorkers,
            double successRate,
            List<QueueMetric> queueMetrics,
            OffsetDateTime generatedAt
    ) {
    }

    public record QueueMetric(
            UUID queueId,
            String queueName,
            long queued,
            long running,
            long completed,
            long failed,
            long deadLettered
    ) {
    }
}
