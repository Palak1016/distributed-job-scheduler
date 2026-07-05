package com.example.scheduler.service;

import com.example.scheduler.api.dto.WorkerDtos;
import com.example.scheduler.api.error.ApiException;
import com.example.scheduler.config.WorkerProperties;
import com.example.scheduler.domain.DeadLetterEntry;
import com.example.scheduler.domain.Job;
import com.example.scheduler.domain.JobExecution;
import com.example.scheduler.domain.JobLog;
import com.example.scheduler.domain.JobQueue;
import com.example.scheduler.domain.RetryHistory;
import com.example.scheduler.domain.ScheduledJob;
import com.example.scheduler.domain.Worker;
import com.example.scheduler.domain.WorkerHeartbeat;
import com.example.scheduler.domain.enums.ExecutionStatus;
import com.example.scheduler.domain.enums.JobStatus;
import com.example.scheduler.domain.enums.JobType;
import com.example.scheduler.domain.enums.ScheduleType;
import com.example.scheduler.domain.enums.WorkerStatus;
import com.example.scheduler.repository.DeadLetterRepository;
import com.example.scheduler.repository.JobExecutionRepository;
import com.example.scheduler.repository.JobLogRepository;
import com.example.scheduler.repository.JobRepository;
import com.example.scheduler.repository.RetryHistoryRepository;
import com.example.scheduler.repository.ScheduledJobRepository;
import com.example.scheduler.repository.WorkerHeartbeatRepository;
import com.example.scheduler.repository.WorkerRepository;
import com.example.scheduler.worker.JobRun;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class WorkerRuntimeService {
    private final WorkerRepository workerRepository;
    private final WorkerHeartbeatRepository heartbeatRepository;
    private final JobRepository jobRepository;
    private final JobExecutionRepository executionRepository;
    private final RetryHistoryRepository retryHistoryRepository;
    private final DeadLetterRepository deadLetterRepository;
    private final JobLogRepository logRepository;
    private final ScheduledJobRepository scheduledJobRepository;
    private final RetryCalculator retryCalculator;
    private final WorkerProperties workerProperties;
    private final DtoMapper mapper;

    public WorkerRuntimeService(WorkerRepository workerRepository,
                                WorkerHeartbeatRepository heartbeatRepository,
                                JobRepository jobRepository,
                                JobExecutionRepository executionRepository,
                                RetryHistoryRepository retryHistoryRepository,
                                DeadLetterRepository deadLetterRepository,
                                JobLogRepository logRepository,
                                ScheduledJobRepository scheduledJobRepository,
                                RetryCalculator retryCalculator,
                                WorkerProperties workerProperties,
                                DtoMapper mapper) {
        this.workerRepository = workerRepository;
        this.heartbeatRepository = heartbeatRepository;
        this.jobRepository = jobRepository;
        this.executionRepository = executionRepository;
        this.retryHistoryRepository = retryHistoryRepository;
        this.deadLetterRepository = deadLetterRepository;
        this.logRepository = logRepository;
        this.scheduledJobRepository = scheduledJobRepository;
        this.retryCalculator = retryCalculator;
        this.workerProperties = workerProperties;
        this.mapper = mapper;
    }

    @Transactional
    public Worker registerLocalWorker() {
        Worker worker = new Worker();
        worker.setName(workerProperties.name());
        worker.setHostname(hostname());
        worker.setProcessId(ManagementFactory.getRuntimeMXBean().getName());
        worker.setStatus(WorkerStatus.ONLINE);
        worker.setActiveJobCount(0);
        worker.setMetadata(Map.of("concurrency", workerProperties.concurrency()));
        return workerRepository.save(worker);
    }

    @Transactional
    public void heartbeat(UUID workerId, int activeJobs, int capacity) {
        Worker worker = workerRepository.findById(workerId)
                .orElseThrow(() -> ApiException.notFound("Worker not found"));
        if (worker.getStatus() != WorkerStatus.DRAINING) {
            worker.setStatus(WorkerStatus.ONLINE);
        }
        worker.setActiveJobCount(activeJobs);
        worker.setLastHeartbeatAt(OffsetDateTime.now());

        WorkerHeartbeat heartbeat = new WorkerHeartbeat();
        heartbeat.setWorker(worker);
        heartbeat.setActiveJobCount(activeJobs);
        heartbeat.setCapacity(capacity);
        heartbeatRepository.save(heartbeat);
    }

    @Transactional
    public void draining(UUID workerId) {
        workerRepository.findById(workerId).ifPresent(worker -> {
            worker.setStatus(WorkerStatus.DRAINING);
            worker.setLastHeartbeatAt(OffsetDateTime.now());
        });
    }

    @Transactional
    public void offline(UUID workerId) {
        workerRepository.findById(workerId).ifPresent(worker -> {
            worker.setStatus(WorkerStatus.OFFLINE);
            worker.setActiveJobCount(0);
            worker.setLastHeartbeatAt(OffsetDateTime.now());
        });
    }

    @Transactional
    public JobRun startExecution(UUID jobId, UUID workerId) {
        Job job = jobRepository.findByIdForUpdate(jobId)
                .orElseThrow(() -> ApiException.notFound("Claimed job not found"));
        Worker worker = workerRepository.findById(workerId)
                .orElseThrow(() -> ApiException.notFound("Worker not found"));
        if (job.getStatus() != JobStatus.CLAIMED || job.getLockedBy() == null || !job.getLockedBy().getId().equals(workerId)) {
            throw ApiException.conflict("Job is no longer leased to this worker");
        }

        job.setStatus(JobStatus.RUNNING);
        job.setAttemptCount(job.getAttemptCount() + 1);
        job.setHeartbeatAt(OffsetDateTime.now());

        JobExecution execution = new JobExecution();
        execution.setJob(job);
        execution.setWorker(worker);
        execution.setAttemptNumber(job.getAttemptCount());
        execution.setStatus(ExecutionStatus.RUNNING);
        execution.setStartedAt(OffsetDateTime.now());
        execution = executionRepository.save(execution);

        writeLog(job, execution, "INFO", "Execution started", Map.of("attempt", job.getAttemptCount()));
        return new JobRun(job.getId(), execution.getId(), job.getType(), new LinkedHashMap<>(job.getPayload()), job.getAttemptCount());
    }

    @Transactional
    public void complete(UUID jobId, UUID executionId, Map<String, Object> result) {
        Job job = jobRepository.findByIdForUpdate(jobId)
                .orElseThrow(() -> ApiException.notFound("Job not found"));
        JobExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> ApiException.notFound("Execution not found"));
        OffsetDateTime finishedAt = OffsetDateTime.now();

        execution.setStatus(ExecutionStatus.SUCCEEDED);
        execution.setFinishedAt(finishedAt);
        execution.setDurationMs(Duration.between(execution.getStartedAt(), finishedAt).toMillis());
        execution.setResultPayload(result == null ? Map.of() : result);

        job.setStatus(JobStatus.COMPLETED);
        job.setLockedBy(null);
        job.setLockedAt(null);
        job.setHeartbeatAt(null);
        job.setLastError(null);
        writeLog(job, execution, "INFO", "Execution completed", Map.of("durationMs", execution.getDurationMs()));

        if (job.getType() == JobType.RECURRING && job.getCronExpression() != null) {
            Job next = createNextRecurring(job);
            writeLog(next, null, "INFO", "Next recurring run scheduled", Map.of("parentJobId", job.getId().toString()));
        }
    }

    @Transactional
    public void fail(UUID jobId, UUID executionId, Exception exception) {
        Job job = jobRepository.findByIdForUpdate(jobId)
                .orElseThrow(() -> ApiException.notFound("Job not found"));
        JobExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> ApiException.notFound("Execution not found"));
        OffsetDateTime finishedAt = OffsetDateTime.now();
        String message = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();

        execution.setStatus(ExecutionStatus.FAILED);
        execution.setFinishedAt(finishedAt);
        execution.setDurationMs(Duration.between(execution.getStartedAt(), finishedAt).toMillis());
        execution.setErrorMessage(message);
        execution.setErrorType(exception.getClass().getName());

        job.setLockedBy(null);
        job.setLockedAt(null);
        job.setHeartbeatAt(null);
        job.setLastError(message);

        if (job.getAttemptCount() < job.getMaxAttempts()) {
            scheduleRetry(job, execution, message);
        } else {
            moveToDeadLetter(job, execution, message);
        }
    }

    @Transactional(readOnly = true)
    public List<WorkerDtos.WorkerResponse> listWorkers() {
        return workerRepository.findAll().stream()
                .map(worker -> mapper.worker(worker, workerProperties.concurrency()))
                .toList();
    }

    private void scheduleRetry(Job job, JobExecution execution, String message) {
        Duration delay = retryCalculator.calculateDelay(job.getQueue().getRetryPolicy(), job.getAttemptCount());
        OffsetDateTime nextRun = OffsetDateTime.now().plus(delay);
        job.setStatus(JobStatus.SCHEDULED);
        job.setAvailableAt(nextRun);
        job.setScheduledAt(nextRun);

        RetryHistory history = new RetryHistory();
        history.setJob(job);
        history.setExecution(execution);
        history.setAttemptNumber(job.getAttemptCount());
        history.setStrategy(job.getQueue().getRetryPolicy().getStrategy());
        history.setDelaySeconds(delay.toSeconds());
        history.setScheduledFor(nextRun);
        history.setErrorMessage(message);
        retryHistoryRepository.save(history);
        writeLog(job, execution, "WARN", "Execution failed; retry scheduled",
                Map.of("delaySeconds", delay.toSeconds(), "nextRun", nextRun.toString()));
    }

    private void moveToDeadLetter(Job job, JobExecution execution, String reason) {
        job.setStatus(JobStatus.DEAD_LETTERED);
        DeadLetterEntry entry = new DeadLetterEntry();
        entry.setJob(job);
        entry.setQueue(job.getQueue());
        entry.setFailedExecution(execution);
        entry.setReason(reason);
        entry.setPayload(job.getPayload());
        entry.setRetryCount(job.getAttemptCount());
        deadLetterRepository.save(entry);
        writeLog(job, execution, "ERROR", "Job moved to dead letter queue", Map.of("reason", reason));
    }

    private Job createNextRecurring(Job completed) {
        JobQueue queue = completed.getQueue();
        OffsetDateTime runAt = nextCronRun(completed.getCronExpression());
        Job next = new Job();
        next.setQueue(queue);
        next.setParentJob(completed);
        next.setType(JobType.RECURRING);
        next.setStatus(JobStatus.SCHEDULED);
        next.setPayload(new LinkedHashMap<>(completed.getPayload()));
        next.setPriority(completed.getPriority());
        next.setCronExpression(completed.getCronExpression());
        next.setScheduledAt(runAt);
        next.setAvailableAt(runAt);
        next.setMaxAttempts(queue.getRetryPolicy().getMaxAttempts());
        next = jobRepository.save(next);

        ScheduledJob scheduledJob = new ScheduledJob();
        scheduledJob.setJob(next);
        scheduledJob.setScheduleType(ScheduleType.RECURRING);
        scheduledJob.setCronExpression(next.getCronExpression());
        scheduledJob.setRunAt(runAt);
        scheduledJobRepository.save(scheduledJob);
        return next;
    }

    private OffsetDateTime nextCronRun(String expression) {
        CronExpression cronExpression = CronExpression.parse(expression.trim());
        var next = cronExpression.next(OffsetDateTime.now(ZoneOffset.UTC).toLocalDateTime());
        if (next == null) {
            throw ApiException.badRequest("Cron expression has no future execution");
        }
        return next.atOffset(ZoneOffset.UTC);
    }

    private void writeLog(Job job, JobExecution execution, String level, String message, Map<String, Object> metadata) {
        JobLog log = new JobLog();
        log.setJob(job);
        log.setExecution(execution);
        log.setLevel(level);
        log.setMessage(message);
        log.setMetadata(metadata == null ? Map.of() : metadata);
        logRepository.save(log);
    }

    private String hostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception ignored) {
            return "unknown-host";
        }
    }
}
