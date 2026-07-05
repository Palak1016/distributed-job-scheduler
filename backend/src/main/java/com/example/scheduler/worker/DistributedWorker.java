package com.example.scheduler.worker;

import com.example.scheduler.config.WorkerProperties;
import com.example.scheduler.domain.Worker;
import com.example.scheduler.service.JobClaimService;
import com.example.scheduler.service.WorkerRuntimeService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@ConditionalOnProperty(prefix = "app.worker", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DistributedWorker {
    private static final Logger log = LoggerFactory.getLogger(DistributedWorker.class);

    private final WorkerProperties properties;
    private final JobClaimService claimService;
    private final WorkerRuntimeService runtimeService;
    private final JobExecutor jobExecutor;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger activeJobs = new AtomicInteger(0);
    private ScheduledExecutorService scheduler;
    private ExecutorService executor;
    private Worker worker;

    public DistributedWorker(WorkerProperties properties,
                             JobClaimService claimService,
                             WorkerRuntimeService runtimeService,
                             JobExecutor jobExecutor) {
        this.properties = properties;
        this.claimService = claimService;
        this.runtimeService = runtimeService;
        this.jobExecutor = jobExecutor;
    }

    @PostConstruct
    void start() {
        if (!properties.enabled()) {
            return;
        }
        worker = runtimeService.registerLocalWorker();
        executor = Executors.newFixedThreadPool(properties.concurrency());
        scheduler = Executors.newScheduledThreadPool(2);
        running.set(true);
        scheduler.scheduleWithFixedDelay(this::pollSafely, 0, properties.pollIntervalMs(), TimeUnit.MILLISECONDS);
        scheduler.scheduleWithFixedDelay(this::heartbeatSafely, 0, properties.heartbeatIntervalMs(), TimeUnit.MILLISECONDS);
        log.info("Worker {} started with concurrency {}", worker.getId(), properties.concurrency());
    }

    @PreDestroy
    void stop() {
        if (worker == null) {
            return;
        }
        running.set(false);
        runtimeService.draining(worker.getId());
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                executor.shutdownNow();
            }
        }
        runtimeService.offline(worker.getId());
        log.info("Worker {} stopped", worker.getId());
    }

    private void pollSafely() {
        try {
            poll();
        } catch (Exception exception) {
            log.warn("Worker poll failed", exception);
        }
    }

    private void poll() {
        if (!running.get() || worker == null) {
            return;
        }
        int capacity = properties.concurrency() - activeJobs.get();
        for (int i = 0; i < capacity; i++) {
            Optional<UUID> jobId = claimService.claimNext(worker.getId());
            if (jobId.isEmpty()) {
                return;
            }
            activeJobs.incrementAndGet();
            executor.submit(() -> runClaimedJob(jobId.get()));
        }
    }

    private void runClaimedJob(UUID jobId) {
        try {
            JobRun run = runtimeService.startExecution(jobId, worker.getId());
            try {
                runtimeService.complete(run.jobId(), run.executionId(), jobExecutor.execute(run));
            } catch (Exception exception) {
                runtimeService.fail(run.jobId(), run.executionId(), exception);
            }
        } catch (Exception exception) {
            log.warn("Unable to execute claimed job {}", jobId, exception);
        } finally {
            activeJobs.decrementAndGet();
        }
    }

    private void heartbeatSafely() {
        try {
            if (worker == null) {
                return;
            }
            runtimeService.heartbeat(worker.getId(), activeJobs.get(), properties.concurrency());
            claimService.heartbeatJobs(worker.getId());
            claimService.recoverStaleJobs(OffsetDateTime.now().minusSeconds(properties.staleHeartbeatSeconds()));
        } catch (Exception exception) {
            log.warn("Worker heartbeat failed", exception);
        }
    }
}
