package com.example.scheduler.api;

import com.example.scheduler.api.dto.QueueDtos;
import com.example.scheduler.service.QueueService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/queues")
public class QueueController {
    private final QueueService queueService;

    public QueueController(QueueService queueService) {
        this.queueService = queueService;
    }

    @PostMapping
    QueueDtos.QueueResponse create(@Valid @RequestBody QueueDtos.CreateQueueRequest request) {
        return queueService.create(request);
    }

    @GetMapping
    List<QueueDtos.QueueResponse> list(@RequestParam UUID projectId) {
        return queueService.list(projectId);
    }

    @GetMapping("/{queueId}")
    QueueDtos.QueueResponse get(@PathVariable UUID queueId) {
        return queueService.get(queueId);
    }

    @PatchMapping("/{queueId}")
    QueueDtos.QueueResponse update(@PathVariable UUID queueId, @Valid @RequestBody QueueDtos.UpdateQueueRequest request) {
        return queueService.update(queueId, request);
    }

    @PostMapping("/{queueId}/pause")
    QueueDtos.QueueResponse pause(@PathVariable UUID queueId) {
        return queueService.pause(queueId);
    }

    @PostMapping("/{queueId}/resume")
    QueueDtos.QueueResponse resume(@PathVariable UUID queueId) {
        return queueService.resume(queueId);
    }

    @GetMapping("/{queueId}/stats")
    QueueDtos.QueueStatsResponse stats(@PathVariable UUID queueId) {
        return queueService.stats(queueId);
    }
}
