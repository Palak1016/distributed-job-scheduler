package com.example.scheduler.service;

import com.example.scheduler.api.dto.JobDtos;
import com.example.scheduler.api.error.ApiException;
import com.example.scheduler.domain.DeadLetterEntry;
import com.example.scheduler.domain.Job;
import com.example.scheduler.domain.JobExecution;
import com.example.scheduler.domain.JobLog;
import com.example.scheduler.domain.JobQueue;
import com.example.scheduler.domain.ScheduledJob;
import com.example.scheduler.domain.enums.ExecutionStatus;
import com.example.scheduler.domain.enums.JobStatus;
import com.example.scheduler.domain.enums.JobType;
import com.example.scheduler.domain.enums.ScheduleType;
import com.example.scheduler.repository.DeadLetterRepository;
import com.example.scheduler.repository.JobExecutionRepository;
import com.example.scheduler.repository.JobLogRepository;
import com.example.scheduler.repository.JobQueueRepository;
import com.example.scheduler.repository.JobRepository;
import com.example.scheduler.repository.OrganizationMemberRepository;
import com.example.scheduler.repository.ProjectRepository;
import com.example.scheduler.repository.ScheduledJobRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class JobService {
    private final AccessGuard accessGuard;
    private final CurrentUserService currentUserService;
    private final OrganizationMemberRepository memberRepository;
    private final ProjectRepository projectRepository;
    private final JobQueueRepository queueRepository;
    private final JobRepository jobRepository;
    private final ScheduledJobRepository scheduledJobRepository;
    private final JobExecutionRepository executionRepository;
    private final JobLogRepository logRepository;
    private final DeadLetterRepository deadLetterRepository;
    private final DtoMapper mapper;

    public JobService(AccessGuard accessGuard,
                      CurrentUserService currentUserService,
                      OrganizationMemberRepository memberRepository,
                      ProjectRepository projectRepository,
                      JobQueueRepository queueRepository,
                      JobRepository jobRepository,
                      ScheduledJobRepository scheduledJobRepository,
                      JobExecutionRepository executionRepository,
                      JobLogRepository logRepository,
                      DeadLetterRepository deadLetterRepository,
                      DtoMapper mapper) {
        this.accessGuard = accessGuard;
        this.currentUserService = currentUserService;
        this.memberRepository = memberRepository;
        this.projectRepository = projectRepository;
        this.queueRepository = queueRepository;
        this.jobRepository = jobRepository;
        this.scheduledJobRepository = scheduledJobRepository;
        this.executionRepository = executionRepository;
        this.logRepository = logRepository;
        this.deadLetterRepository = deadLetterRepository;
        this.mapper = mapper;
    }

    @Transactional
    public JobDtos.JobResponse create(JobDtos.CreateJobRequest request) {
        JobQueue queue = accessGuard.requireQueue(request.queueId());
        if (request.type() == JobType.BATCH) {
            throw ApiException.badRequest("Use /api/jobs/batch to create batch jobs");
        }
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            var existing = jobRepository.findByQueueIdAndIdempotencyKey(queue.getId(), request.idempotencyKey().trim());
            if (existing.isPresent()) {
                return mapper.job(existing.get());
            }
        }
        Job job = buildJob(queue, request.type(), request.payload(), request.priority(), request.idempotencyKey(), null);
        applyScheduling(job, request);
        Job saved = jobRepository.save(job);
        persistScheduleMetadata(saved);
        writeLog(saved, null, "INFO", "Job created", Map.of("type", saved.getType().name()));
        return mapper.job(saved);
    }

    @Transactional
    public JobDtos.BatchJobResponse createBatch(JobDtos.BatchJobRequest request) {
        JobQueue queue = accessGuard.requireQueue(request.queueId());
        UUID batchId = UUID.randomUUID();
        List<JobDtos.JobResponse> jobs = new ArrayList<>();
        for (Map<String, Object> payload : request.payloads()) {
            Job job = buildJob(queue, JobType.BATCH, payload, request.priority(), null, batchId);
            job.setStatus(JobStatus.QUEUED);
            job.setAvailableAt(OffsetDateTime.now());
            Job saved = jobRepository.save(job);
            writeLog(saved, null, "INFO", "Batch job created", Map.of("batchId", batchId.toString()));
            jobs.add(mapper.job(saved));
        }
        return new JobDtos.BatchJobResponse(batchId, jobs);
    }

    @Transactional(readOnly = true)
    public Page<JobDtos.JobResponse> list(UUID queueId, JobStatus status, Pageable pageable) {
        List<UUID> queueIds;
        if (queueId != null) {
            accessGuard.requireQueue(queueId);
            queueIds = List.of(queueId);
        } else {
            queueIds = accessibleQueueIds();
            if (queueIds.isEmpty()) {
                return Page.empty(pageable);
            }
        }
        Specification<Job> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(root.get("queue").get("id").in(queueIds));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return jobRepository.findAll(specification, pageable).map(mapper::job);
    }

    @Transactional(readOnly = true)
    public JobDtos.JobResponse get(UUID jobId) {
        return mapper.job(accessGuard.requireJob(jobId));
    }

    @Transactional(readOnly = true)
    public Page<JobDtos.JobExecutionResponse> executions(UUID jobId, Pageable pageable) {
        accessGuard.requireJob(jobId);
        return executionRepository.findByJobIdOrderByStartedAtDesc(jobId, pageable).map(mapper::execution);
    }

    @Transactional(readOnly = true)
    public Page<JobDtos.JobLogResponse> logs(UUID jobId, Pageable pageable) {
        accessGuard.requireJob(jobId);
        return logRepository.findByJobIdOrderByCreatedAtDesc(jobId, pageable).map(mapper::log);
    }

    @Transactional(readOnly = true)
    public Page<JobDtos.DeadLetterResponse> deadLetters(UUID queueId, Pageable pageable) {
        accessGuard.requireQueue(queueId);
        return deadLetterRepository.findByQueueId(queueId, pageable).map(mapper::deadLetter);
    }

    @Transactional
    public JobDtos.JobResponse cancel(UUID jobId) {
        Job job = accessGuard.requireJob(jobId);
        if (job.getStatus() != JobStatus.QUEUED && job.getStatus() != JobStatus.SCHEDULED) {
            throw ApiException.badRequest("Only queued or scheduled jobs can be cancelled");
        }
        job.setStatus(JobStatus.CANCELLED);
        writeLog(job, null, "WARN", "Job cancelled by user", Map.of());
        return mapper.job(job);
    }

    @Transactional
    public JobDtos.RetryJobResponse replay(UUID jobId) {
        Job original = accessGuard.requireJob(jobId);
        if (original.getStatus() != JobStatus.DEAD_LETTERED && original.getStatus() != JobStatus.FAILED && original.getStatus() != JobStatus.CANCELLED) {
            throw ApiException.badRequest("Only failed, cancelled, or dead-lettered jobs can be retried");
        }
        Job replay = buildJob(original.getQueue(), original.getType(), original.getPayload(), original.getPriority(), null, null);
        replay.setParentJob(original);
        replay.setCronExpression(original.getCronExpression());
        replay.setStatus(JobStatus.QUEUED);
        replay.setAvailableAt(OffsetDateTime.now());
        Job saved = jobRepository.save(replay);

        deadLetterRepository.findByJobId(original.getId()).ifPresent(entry -> {
            entry.setReplayedAt(OffsetDateTime.now());
            entry.setReplayedJob(saved);
        });
        writeLog(original, null, "INFO", "Job replay requested", Map.of("replayedJobId", saved.getId().toString()));
        writeLog(saved, null, "INFO", "Job replay created", Map.of("sourceJobId", original.getId().toString()));
        return new JobDtos.RetryJobResponse(mapper.job(saved));
    }

    @Transactional
    public JobDtos.RetryJobResponse replayDeadLetter(UUID entryId) {
        DeadLetterEntry entry = deadLetterRepository.findById(entryId)
                .orElseThrow(() -> ApiException.notFound("Dead letter entry not found"));
        accessGuard.requireQueue(entry.getQueue().getId());
        return replay(entry.getJob().getId());
    }

    private Job buildJob(JobQueue queue, JobType type, Map<String, Object> payload, int priority, String idempotencyKey, UUID batchId) {
        Job job = new Job();
        job.setQueue(queue);
        job.setType(type);
        job.setPayload(payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload));
        job.setPriority(priority);
        job.setBatchId(batchId);
        job.setIdempotencyKey(idempotencyKey == null || idempotencyKey.isBlank() ? null : idempotencyKey.trim());
        job.setAttemptCount(0);
        job.setMaxAttempts(queue.getRetryPolicy().getMaxAttempts());
        return job;
    }

    private void applyScheduling(Job job, JobDtos.CreateJobRequest request) {
        OffsetDateTime now = OffsetDateTime.now();
        switch (request.type()) {
            case IMMEDIATE -> {
                job.setStatus(JobStatus.QUEUED);
                job.setAvailableAt(now);
            }
            case DELAYED -> {
                long delay = request.delaySeconds() == null ? 0L : request.delaySeconds();
                OffsetDateTime runAt = now.plusSeconds(delay);
                job.setStatus(JobStatus.SCHEDULED);
                job.setScheduledAt(runAt);
                job.setAvailableAt(runAt);
            }
            case SCHEDULED -> {
                if (request.scheduledAt() == null) {
                    throw ApiException.badRequest("scheduledAt is required for scheduled jobs");
                }
                job.setStatus(JobStatus.SCHEDULED);
                job.setScheduledAt(request.scheduledAt());
                job.setAvailableAt(request.scheduledAt());
            }
            case RECURRING -> {
                if (request.cronExpression() == null || request.cronExpression().isBlank()) {
                    throw ApiException.badRequest("cronExpression is required for recurring jobs");
                }
                OffsetDateTime runAt = nextCronRun(request.cronExpression());
                job.setStatus(JobStatus.SCHEDULED);
                job.setCronExpression(request.cronExpression().trim());
                job.setScheduledAt(runAt);
                job.setAvailableAt(runAt);
            }
            case BATCH -> throw ApiException.badRequest("Use batch creation endpoint for BATCH jobs");
        }
    }

    private void persistScheduleMetadata(Job job) {
        if (job.getStatus() != JobStatus.SCHEDULED) {
            return;
        }
        ScheduledJob scheduledJob = new ScheduledJob();
        scheduledJob.setJob(job);
        scheduledJob.setRunAt(job.getScheduledAt() == null ? job.getAvailableAt() : job.getScheduledAt());
        scheduledJob.setCronExpression(job.getCronExpression());
        scheduledJob.setScheduleType(job.getType() == JobType.RECURRING ? ScheduleType.RECURRING :
                job.getType() == JobType.DELAYED ? ScheduleType.DELAYED : ScheduleType.SCHEDULED);
        scheduledJobRepository.save(scheduledJob);
    }

    OffsetDateTime nextCronRun(String expression) {
        try {
            CronExpression cronExpression = CronExpression.parse(expression.trim());
            var next = cronExpression.next(OffsetDateTime.now(ZoneOffset.UTC).toLocalDateTime());
            if (next == null) {
                throw ApiException.badRequest("Cron expression has no next execution");
            }
            return next.atOffset(ZoneOffset.UTC);
        } catch (IllegalArgumentException exception) {
            throw ApiException.badRequest("Invalid cron expression");
        }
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

    private List<UUID> accessibleQueueIds() {
        List<UUID> organizationIds = memberRepository.findByUserId(currentUserService.principal().id()).stream()
                .map(member -> member.getOrganization().getId())
                .toList();
        List<UUID> projectIds = organizationIds.stream()
                .flatMap(id -> projectRepository.findByOrganizationId(id).stream())
                .map(project -> project.getId())
                .toList();
        if (projectIds.isEmpty()) {
            return List.of();
        }
        return queueRepository.findByProjectIdIn(projectIds).stream()
                .map(queue -> queue.getId())
                .toList();
    }
}
