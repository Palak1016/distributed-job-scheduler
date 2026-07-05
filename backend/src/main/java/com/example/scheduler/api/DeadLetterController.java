package com.example.scheduler.api;

import com.example.scheduler.api.dto.JobDtos;
import com.example.scheduler.service.JobService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/dead-letter")
public class DeadLetterController {
    private final JobService jobService;

    public DeadLetterController(JobService jobService) {
        this.jobService = jobService;
    }

    @GetMapping
    Page<JobDtos.DeadLetterResponse> list(@RequestParam UUID queueId,
                                          @PageableDefault(size = 20) Pageable pageable) {
        return jobService.deadLetters(queueId, pageable);
    }

    @PostMapping("/{entryId}/replay")
    JobDtos.RetryJobResponse replay(@PathVariable UUID entryId) {
        return jobService.replayDeadLetter(entryId);
    }
}
