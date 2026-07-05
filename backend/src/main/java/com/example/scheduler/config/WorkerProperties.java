package com.example.scheduler.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.worker")
public record WorkerProperties(
        boolean enabled,
        String name,
        long pollIntervalMs,
        long heartbeatIntervalMs,
        long staleHeartbeatSeconds,
        int concurrency
) {
}
