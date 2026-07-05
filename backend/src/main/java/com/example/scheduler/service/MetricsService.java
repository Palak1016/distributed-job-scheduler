package com.example.scheduler.service;

import com.example.scheduler.api.dto.MetricsDtos;
import com.example.scheduler.domain.JobQueue;
import com.example.scheduler.domain.enums.JobStatus;
import com.example.scheduler.domain.enums.WorkerStatus;
import com.example.scheduler.repository.JobQueueRepository;
import com.example.scheduler.repository.JobRepository;
import com.example.scheduler.repository.OrganizationMemberRepository;
import com.example.scheduler.repository.ProjectRepository;
import com.example.scheduler.repository.WorkerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class MetricsService {
    private final CurrentUserService currentUserService;
    private final OrganizationMemberRepository memberRepository;
    private final ProjectRepository projectRepository;
    private final JobQueueRepository queueRepository;
    private final JobRepository jobRepository;
    private final WorkerRepository workerRepository;

    public MetricsService(CurrentUserService currentUserService,
                          OrganizationMemberRepository memberRepository,
                          ProjectRepository projectRepository,
                          JobQueueRepository queueRepository,
                          JobRepository jobRepository,
                          WorkerRepository workerRepository) {
        this.currentUserService = currentUserService;
        this.memberRepository = memberRepository;
        this.projectRepository = projectRepository;
        this.queueRepository = queueRepository;
        this.jobRepository = jobRepository;
        this.workerRepository = workerRepository;
    }

    @Transactional(readOnly = true)
    public MetricsDtos.DashboardMetricsResponse dashboard() {
        List<UUID> organizationIds = memberRepository.findByUserId(currentUserService.principal().id()).stream()
                .map(member -> member.getOrganization().getId())
                .toList();
        List<UUID> projectIds = organizationIds.stream()
                .flatMap(id -> projectRepository.findByOrganizationId(id).stream())
                .map(project -> project.getId())
                .toList();
        List<JobQueue> queues = projectIds.isEmpty() ? List.of() : queueRepository.findByProjectIdIn(projectIds);

        List<MetricsDtos.QueueMetric> queueMetrics = queues.stream()
                .map(this::queueMetric)
                .toList();
        long queued = queueMetrics.stream().mapToLong(MetricsDtos.QueueMetric::queued).sum();
        long running = queueMetrics.stream().mapToLong(MetricsDtos.QueueMetric::running).sum();
        long completed = queueMetrics.stream().mapToLong(MetricsDtos.QueueMetric::completed).sum();
        long failed = queueMetrics.stream().mapToLong(MetricsDtos.QueueMetric::failed).sum();
        long dead = queueMetrics.stream().mapToLong(MetricsDtos.QueueMetric::deadLettered).sum();
        long totalJobs = queued + running + completed + failed + dead;
        double successRate = completed + failed + dead == 0 ? 1.0 : completed / (double) (completed + failed + dead);

        return new MetricsDtos.DashboardMetricsResponse(
                projectIds.size(),
                queues.size(),
                totalJobs,
                queued,
                running,
                completed,
                dead,
                workerRepository.findByStatus(WorkerStatus.ONLINE).size(),
                successRate,
                queueMetrics,
                OffsetDateTime.now()
        );
    }

    private MetricsDtos.QueueMetric queueMetric(JobQueue queue) {
        return new MetricsDtos.QueueMetric(
                queue.getId(),
                queue.getName(),
                jobRepository.countByQueueIdAndStatus(queue.getId(), JobStatus.QUEUED)
                        + jobRepository.countByQueueIdAndStatus(queue.getId(), JobStatus.SCHEDULED),
                jobRepository.countByQueueIdAndStatus(queue.getId(), JobStatus.RUNNING),
                jobRepository.countByQueueIdAndStatus(queue.getId(), JobStatus.COMPLETED),
                jobRepository.countByQueueIdAndStatus(queue.getId(), JobStatus.FAILED),
                jobRepository.countByQueueIdAndStatus(queue.getId(), JobStatus.DEAD_LETTERED)
        );
    }
}
