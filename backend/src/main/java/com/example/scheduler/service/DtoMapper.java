package com.example.scheduler.service;

import com.example.scheduler.api.dto.JobDtos;
import com.example.scheduler.api.dto.ProjectDtos;
import com.example.scheduler.api.dto.QueueDtos;
import com.example.scheduler.api.dto.WorkerDtos;
import com.example.scheduler.domain.Job;
import com.example.scheduler.domain.JobExecution;
import com.example.scheduler.domain.JobLog;
import com.example.scheduler.domain.JobQueue;
import com.example.scheduler.domain.Project;
import com.example.scheduler.domain.RetryPolicy;
import com.example.scheduler.domain.Worker;
import com.example.scheduler.domain.DeadLetterEntry;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class DtoMapper {
    public ProjectDtos.ProjectResponse project(Project project) {
        return new ProjectDtos.ProjectResponse(
                project.getId(),
                project.getOrganization().getId(),
                project.getName(),
                project.getKey(),
                project.getDescription(),
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }

    public QueueDtos.QueueResponse queue(JobQueue queue) {
        return new QueueDtos.QueueResponse(
                queue.getId(),
                queue.getProject().getId(),
                queue.getName(),
                queue.getDescription(),
                queue.getPriority(),
                queue.getConcurrencyLimit(),
                queue.getStatus(),
                retryPolicy(queue.getRetryPolicy()),
                queue.getCreatedAt(),
                queue.getUpdatedAt()
        );
    }

    public QueueDtos.RetryPolicyResponse retryPolicy(RetryPolicy policy) {
        return new QueueDtos.RetryPolicyResponse(
                policy.getId(),
                policy.getName(),
                policy.getStrategy(),
                policy.getMaxAttempts(),
                policy.getInitialDelaySeconds(),
                policy.getMaxDelaySeconds(),
                policy.getMultiplier()
        );
    }

    public JobDtos.JobResponse job(Job job) {
        UUID workerId = job.getLockedBy() == null ? null : job.getLockedBy().getId();
        return new JobDtos.JobResponse(
                job.getId(),
                job.getQueue().getId(),
                job.getBatchId(),
                job.getType(),
                job.getStatus(),
                job.getPayload(),
                job.getPriority(),
                job.getIdempotencyKey(),
                job.getCronExpression(),
                job.getScheduledAt(),
                job.getAvailableAt(),
                workerId,
                job.getAttemptCount(),
                job.getMaxAttempts(),
                job.getLastError(),
                job.getCreatedAt(),
                job.getUpdatedAt()
        );
    }

    public JobDtos.JobExecutionResponse execution(JobExecution execution) {
        return new JobDtos.JobExecutionResponse(
                execution.getId(),
                execution.getJob().getId(),
                execution.getWorker() == null ? null : execution.getWorker().getId(),
                execution.getAttemptNumber(),
                execution.getStatus(),
                execution.getStartedAt(),
                execution.getFinishedAt(),
                execution.getDurationMs(),
                execution.getResultPayload(),
                execution.getErrorMessage(),
                execution.getErrorType()
        );
    }

    public JobDtos.JobLogResponse log(JobLog log) {
        return new JobDtos.JobLogResponse(
                log.getId(),
                log.getJob().getId(),
                log.getExecution() == null ? null : log.getExecution().getId(),
                log.getLevel(),
                log.getMessage(),
                log.getMetadata(),
                log.getCreatedAt()
        );
    }

    public WorkerDtos.WorkerResponse worker(Worker worker, int capacity) {
        return new WorkerDtos.WorkerResponse(
                worker.getId(),
                worker.getName(),
                worker.getHostname(),
                worker.getProcessId(),
                worker.getStatus(),
                worker.getActiveJobCount(),
                capacity,
                worker.getMetadata(),
                worker.getStartedAt(),
                worker.getLastHeartbeatAt()
        );
    }

    public JobDtos.DeadLetterResponse deadLetter(DeadLetterEntry entry) {
        return new JobDtos.DeadLetterResponse(
                entry.getId(),
                entry.getJob().getId(),
                entry.getQueue().getId(),
                entry.getFailedExecution() == null ? null : entry.getFailedExecution().getId(),
                entry.getReason(),
                entry.getPayload(),
                entry.getFailedAt(),
                entry.getRetryCount(),
                entry.getReplayedAt(),
                entry.getReplayedJob() == null ? null : entry.getReplayedJob().getId()
        );
    }
}
