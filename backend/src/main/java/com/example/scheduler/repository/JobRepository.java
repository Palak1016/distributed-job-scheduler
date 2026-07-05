package com.example.scheduler.repository;

import com.example.scheduler.domain.Job;
import com.example.scheduler.domain.enums.JobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID>, JpaSpecificationExecutor<Job> {
    Optional<Job> findByQueueIdAndIdempotencyKey(UUID queueId, String idempotencyKey);

    Page<Job> findByQueueId(UUID queueId, Pageable pageable);

    List<Job> findByBatchId(UUID batchId);

    long countByQueueIdAndStatus(UUID queueId, JobStatus status);

    long countByStatus(JobStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from Job j join fetch j.queue q join fetch q.retryPolicy where j.id = :id")
    Optional<Job> findByIdForUpdate(@Param("id") UUID id);

    @Modifying
    @Query("update Job j set j.status = :status where j.id = :id")
    int updateStatus(@Param("id") UUID id, @Param("status") JobStatus status);
}
