package com.example.scheduler.repository;

import com.example.scheduler.domain.DeadLetterEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DeadLetterRepository extends JpaRepository<DeadLetterEntry, UUID> {
    Page<DeadLetterEntry> findByQueueId(UUID queueId, Pageable pageable);

    Optional<DeadLetterEntry> findByJobId(UUID jobId);
}
