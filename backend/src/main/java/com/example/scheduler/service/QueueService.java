package com.example.scheduler.service;

import com.example.scheduler.api.dto.QueueDtos;
import com.example.scheduler.domain.JobQueue;
import com.example.scheduler.domain.Project;
import com.example.scheduler.domain.RetryPolicy;
import com.example.scheduler.domain.enums.JobStatus;
import com.example.scheduler.domain.enums.QueueStatus;
import com.example.scheduler.repository.JobQueueRepository;
import com.example.scheduler.repository.JobRepository;
import com.example.scheduler.repository.RetryPolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class QueueService {
    private final AccessGuard accessGuard;
    private final JobQueueRepository queueRepository;
    private final RetryPolicyRepository retryPolicyRepository;
    private final JobRepository jobRepository;
    private final DtoMapper mapper;

    public QueueService(AccessGuard accessGuard,
                        JobQueueRepository queueRepository,
                        RetryPolicyRepository retryPolicyRepository,
                        JobRepository jobRepository,
                        DtoMapper mapper) {
        this.accessGuard = accessGuard;
        this.queueRepository = queueRepository;
        this.retryPolicyRepository = retryPolicyRepository;
        this.jobRepository = jobRepository;
        this.mapper = mapper;
    }

    @Transactional
    public QueueDtos.QueueResponse create(QueueDtos.CreateQueueRequest request) {
        Project project = accessGuard.requireProject(request.projectId());
        RetryPolicy retryPolicy = retryPolicyRepository.save(toRetryPolicy(request.retryPolicy()));

        JobQueue queue = new JobQueue();
        queue.setProject(project);
        queue.setRetryPolicy(retryPolicy);
        queue.setName(request.name().trim());
        queue.setDescription(request.description());
        queue.setPriority(request.priority());
        queue.setConcurrencyLimit(request.concurrencyLimit());
        queue.setStatus(QueueStatus.ACTIVE);
        return mapper.queue(queueRepository.save(queue));
    }

    @Transactional(readOnly = true)
    public List<QueueDtos.QueueResponse> list(UUID projectId) {
        accessGuard.requireProject(projectId);
        return queueRepository.findByProjectId(projectId).stream().map(mapper::queue).toList();
    }

    @Transactional(readOnly = true)
    public QueueDtos.QueueResponse get(UUID queueId) {
        return mapper.queue(accessGuard.requireQueue(queueId));
    }

    @Transactional
    public QueueDtos.QueueResponse update(UUID queueId, QueueDtos.UpdateQueueRequest request) {
        JobQueue queue = accessGuard.requireQueue(queueId);
        if (request.description() != null) {
            queue.setDescription(request.description());
        }
        if (request.priority() != null) {
            queue.setPriority(request.priority());
        }
        if (request.concurrencyLimit() != null) {
            queue.setConcurrencyLimit(request.concurrencyLimit());
        }
        if (request.status() != null) {
            queue.setStatus(request.status());
        }
        if (request.retryPolicy() != null) {
            applyRetryPolicy(queue.getRetryPolicy(), request.retryPolicy());
        }
        return mapper.queue(queue);
    }

    @Transactional
    public QueueDtos.QueueResponse pause(UUID queueId) {
        JobQueue queue = accessGuard.requireQueue(queueId);
        queue.setStatus(QueueStatus.PAUSED);
        return mapper.queue(queue);
    }

    @Transactional
    public QueueDtos.QueueResponse resume(UUID queueId) {
        JobQueue queue = accessGuard.requireQueue(queueId);
        queue.setStatus(QueueStatus.ACTIVE);
        return mapper.queue(queue);
    }

    @Transactional(readOnly = true)
    public QueueDtos.QueueStatsResponse stats(UUID queueId) {
        accessGuard.requireQueue(queueId);
        return new QueueDtos.QueueStatsResponse(
                queueId,
                jobRepository.countByQueueIdAndStatus(queueId, JobStatus.QUEUED),
                jobRepository.countByQueueIdAndStatus(queueId, JobStatus.SCHEDULED),
                jobRepository.countByQueueIdAndStatus(queueId, JobStatus.RUNNING),
                jobRepository.countByQueueIdAndStatus(queueId, JobStatus.COMPLETED),
                jobRepository.countByQueueIdAndStatus(queueId, JobStatus.FAILED),
                jobRepository.countByQueueIdAndStatus(queueId, JobStatus.DEAD_LETTERED),
                jobRepository.countByQueueIdAndStatus(queueId, JobStatus.CANCELLED)
        );
    }

    private RetryPolicy toRetryPolicy(QueueDtos.RetryPolicyRequest request) {
        RetryPolicy policy = new RetryPolicy();
        applyRetryPolicy(policy, request);
        return policy;
    }

    private void applyRetryPolicy(RetryPolicy policy, QueueDtos.RetryPolicyRequest request) {
        policy.setName(request.name().trim());
        policy.setStrategy(request.strategy());
        policy.setMaxAttempts(request.maxAttempts());
        policy.setInitialDelaySeconds(request.initialDelaySeconds());
        policy.setMaxDelaySeconds(request.maxDelaySeconds());
        policy.setMultiplier(request.multiplier() == null ? BigDecimal.valueOf(2.0) : request.multiplier());
    }
}
