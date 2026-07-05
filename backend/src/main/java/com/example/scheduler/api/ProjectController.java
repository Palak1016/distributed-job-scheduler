package com.example.scheduler.api;

import com.example.scheduler.api.dto.ProjectDtos;
import com.example.scheduler.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {
    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping
    ProjectDtos.ProjectResponse create(@Valid @RequestBody ProjectDtos.CreateProjectRequest request) {
        return projectService.create(request);
    }

    @GetMapping
    List<ProjectDtos.ProjectResponse> list(@RequestParam(required = false) UUID organizationId) {
        return projectService.list(organizationId);
    }

    @GetMapping("/{projectId}")
    ProjectDtos.ProjectResponse get(@PathVariable UUID projectId) {
        return projectService.get(projectId);
    }
}
