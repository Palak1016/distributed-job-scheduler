package com.example.scheduler.repository;

import com.example.scheduler.domain.WorkerHeartbeat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WorkerHeartbeatRepository extends JpaRepository<WorkerHeartbeat, UUID> {
}
