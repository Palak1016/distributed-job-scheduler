package com.example.scheduler.service;

import com.example.scheduler.api.error.ApiException;
import com.example.scheduler.domain.Job;
import com.example.scheduler.domain.JobQueue;
import com.example.scheduler.domain.Organization;
import com.example.scheduler.domain.Project;
import com.example.scheduler.repository.JobQueueRepository;
import com.example.scheduler.repository.JobRepository;
import com.example.scheduler.repository.OrganizationMemberRepository;
import com.example.scheduler.repository.OrganizationRepository;
import com.example.scheduler.repository.ProjectRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AccessGuard {
    private final CurrentUserService currentUserService;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final ProjectRepository projectRepository;
    private final JobQueueRepository queueRepository;
    private final JobRepository jobRepository;

    public AccessGuard(CurrentUserService currentUserService,
                       OrganizationRepository organizationRepository,
                       OrganizationMemberRepository memberRepository,
                       ProjectRepository projectRepository,
                       JobQueueRepository queueRepository,
                       JobRepository jobRepository) {
        this.currentUserService = currentUserService;
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
        this.projectRepository = projectRepository;
        this.queueRepository = queueRepository;
        this.jobRepository = jobRepository;
    }

    public Organization requireOrganization(UUID organizationId) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> ApiException.notFound("Organization not found"));
        boolean member = memberRepository.existsByOrganizationIdAndUserId(organizationId, currentUserService.principal().id());
        if (!member) {
            throw ApiException.forbidden("You are not a member of this organization");
        }
        return organization;
    }

    public Project requireProject(UUID projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> ApiException.notFound("Project not found"));
        requireOrganization(project.getOrganization().getId());
        return project;
    }

    public JobQueue requireQueue(UUID queueId) {
        JobQueue queue = queueRepository.findById(queueId)
                .orElseThrow(() -> ApiException.notFound("Queue not found"));
        requireProject(queue.getProject().getId());
        return queue;
    }

    public Job requireJob(UUID jobId) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> ApiException.notFound("Job not found"));
        requireQueue(job.getQueue().getId());
        return job;
    }
}
