package com.example.scheduler.repository;

import com.example.scheduler.domain.JobLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JobLogRepository extends JpaRepository<JobLog, UUID> {
    Page<JobLog> findByJobIdOrderByCreatedAtDesc(UUID jobId, Pageable pageable);
}
