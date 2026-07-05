package com.example.scheduler.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

@Entity
@Table(name = "worker_heartbeats")
public class WorkerHeartbeat extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "worker_id")
    private Worker worker;

    @Column(name = "active_job_count", nullable = false)
    private int activeJobCount;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "observed_at", nullable = false)
    private OffsetDateTime observedAt;

    @PrePersist
    void prePersist() {
        observedAt = OffsetDateTime.now();
    }

    public Worker getWorker() {
        return worker;
    }

    public void setWorker(Worker worker) {
        this.worker = worker;
    }

    public int getActiveJobCount() {
        return activeJobCount;
    }

    public void setActiveJobCount(int activeJobCount) {
        this.activeJobCount = activeJobCount;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public OffsetDateTime getObservedAt() {
        return observedAt;
    }
}
