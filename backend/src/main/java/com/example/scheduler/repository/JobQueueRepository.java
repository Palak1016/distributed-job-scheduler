package com.example.scheduler.repository;

import com.example.scheduler.domain.JobQueue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobQueueRepository extends JpaRepository<JobQueue, UUID> {
    List<JobQueue> findByProjectId(UUID projectId);

    List<JobQueue> findByProjectIdIn(Collection<UUID> projectIds);

    Optional<JobQueue> findByProjectIdAndNameIgnoreCase(UUID projectId, String name);
}
