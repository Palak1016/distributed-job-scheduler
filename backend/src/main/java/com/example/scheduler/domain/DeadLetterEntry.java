package com.example.scheduler.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "dead_letter_queue")
public class DeadLetterEntry extends BaseEntity {
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id")
    private Job job;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "queue_id")
    private JobQueue queue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "failed_execution_id")
    private JobExecution failedExecution;

    @Column(nullable = false, columnDefinition = "text")
    private String reason;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> payload = new LinkedHashMap<>();

    @Column(name = "failed_at", nullable = false)
    private OffsetDateTime failedAt;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "replayed_at")
    private OffsetDateTime replayedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "replayed_job_id")
    private Job replayedJob;

    @PrePersist
    void prePersist() {
        failedAt = OffsetDateTime.now();
    }

    public Job getJob() {
        return job;
    }

    public void setJob(Job job) {
        this.job = job;
    }

    public JobQueue getQueue() {
        return queue;
    }

    public void setQueue(JobQueue queue) {
        this.queue = queue;
    }

    public JobExecution getFailedExecution() {
        return failedExecution;
    }

    public void setFailedExecution(JobExecution failedExecution) {
        this.failedExecution = failedExecution;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public void setPayload(Map<String, Object> payload) {
        this.payload = payload;
    }

    public OffsetDateTime getFailedAt() {
        return failedAt;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(int retryCount) {
        this.retryCount = retryCount;
    }

    public OffsetDateTime getReplayedAt() {
        return replayedAt;
    }

    public void setReplayedAt(OffsetDateTime replayedAt) {
        this.replayedAt = replayedAt;
    }

    public Job getReplayedJob() {
        return replayedJob;
    }

    public void setReplayedJob(Job replayedJob) {
        this.replayedJob = replayedJob;
    }
}
