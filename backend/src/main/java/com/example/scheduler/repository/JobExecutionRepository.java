package com.example.scheduler.repository;

import com.example.scheduler.domain.JobExecution;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JobExecutionRepository extends JpaRepository<JobExecution, UUID> {
    Page<JobExecution> findByJobIdOrderByStartedAtDesc(UUID jobId, Pageable pageable);
}
