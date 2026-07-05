package com.example.scheduler.service;

import com.example.scheduler.api.dto.ProjectDtos;
import com.example.scheduler.domain.Organization;
import com.example.scheduler.domain.Project;
import com.example.scheduler.repository.OrganizationMemberRepository;
import com.example.scheduler.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ProjectService {
    private final AccessGuard accessGuard;
    private final CurrentUserService currentUserService;
    private final OrganizationMemberRepository memberRepository;
    private final ProjectRepository projectRepository;
    private final DtoMapper mapper;

    public ProjectService(AccessGuard accessGuard,
                          CurrentUserService currentUserService,
                          OrganizationMemberRepository memberRepository,
                          ProjectRepository projectRepository,
                          DtoMapper mapper) {
        this.accessGuard = accessGuard;
        this.currentUserService = currentUserService;
        this.memberRepository = memberRepository;
        this.projectRepository = projectRepository;
        this.mapper = mapper;
    }

    @Transactional
    public ProjectDtos.ProjectResponse create(ProjectDtos.CreateProjectRequest request) {
        Organization organization = accessGuard.requireOrganization(request.organizationId());
        Project project = new Project();
        project.setOrganization(organization);
        project.setName(request.name().trim());
        project.setKey(request.key().trim());
        project.setDescription(request.description());
        return mapper.project(projectRepository.save(project));
    }

    @Transactional(readOnly = true)
    public List<ProjectDtos.ProjectResponse> list(UUID organizationId) {
        if (organizationId != null) {
            accessGuard.requireOrganization(organizationId);
            return projectRepository.findByOrganizationId(organizationId).stream().map(mapper::project).toList();
        }
        return memberRepository.findByUserId(currentUserService.principal().id()).stream()
                .flatMap(member -> projectRepository.findByOrganizationId(member.getOrganization().getId()).stream())
                .map(mapper::project)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectDtos.ProjectResponse get(UUID projectId) {
        return mapper.project(accessGuard.requireProject(projectId));
    }
}
