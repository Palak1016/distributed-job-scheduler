package com.example.scheduler.repository;

import com.example.scheduler.domain.RetryHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RetryHistoryRepository extends JpaRepository<RetryHistory, UUID> {
    Page<RetryHistory> findByJobIdOrderByCreatedAtDesc(UUID jobId, Pageable pageable);
}
