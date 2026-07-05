package com.example.scheduler.api;

import com.example.scheduler.api.dto.WorkerDtos;
import com.example.scheduler.service.WorkerRuntimeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/workers")
public class WorkerController {
    private final WorkerRuntimeService workerRuntimeService;

    public WorkerController(WorkerRuntimeService workerRuntimeService) {
        this.workerRuntimeService = workerRuntimeService;
    }

    @GetMapping
    List<WorkerDtos.WorkerResponse> list() {
        return workerRuntimeService.listWorkers();
    }
}
