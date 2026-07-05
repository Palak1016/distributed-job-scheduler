package com.example.scheduler.api;

import com.example.scheduler.api.dto.JobDtos;
import com.example.scheduler.domain.enums.JobStatus;
import com.example.scheduler.service.JobService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/jobs")
public class JobController {
    private final JobService jobService;

    public JobController(JobService jobService) {
        this.jobService = jobService;
    }

    @PostMapping
    JobDtos.JobResponse create(@Valid @RequestBody JobDtos.CreateJobRequest request) {
        return jobService.create(request);
    }

    @PostMapping("/batch")
    JobDtos.BatchJobResponse createBatch(@Valid @RequestBody JobDtos.BatchJobRequest request) {
        return jobService.createBatch(request);
    }

    @GetMapping
    Page<JobDtos.JobResponse> list(@RequestParam(required = false) UUID queueId,
                                   @RequestParam(required = false) JobStatus status,
                                   @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return jobService.list(queueId, status, pageable);
    }

    @GetMapping("/{jobId}")
    JobDtos.JobResponse get(@PathVariable UUID jobId) {
        return jobService.get(jobId);
    }

    @PostMapping("/{jobId}/cancel")
    JobDtos.JobResponse cancel(@PathVariable UUID jobId) {
        return jobService.cancel(jobId);
    }

    @PostMapping("/{jobId}/retry")
    JobDtos.RetryJobResponse retry(@PathVariable UUID jobId) {
        return jobService.replay(jobId);
    }

    @GetMapping("/{jobId}/executions")
    Page<JobDtos.JobExecutionResponse> executions(@PathVariable UUID jobId,
                                                  @PageableDefault(size = 20) Pageable pageable) {
        return jobService.executions(jobId, pageable);
    }

    @GetMapping("/{jobId}/logs")
    Page<JobDtos.JobLogResponse> logs(@PathVariable UUID jobId,
                                      @PageableDefault(size = 50) Pageable pageable) {
        return jobService.logs(jobId, pageable);
    }
}
