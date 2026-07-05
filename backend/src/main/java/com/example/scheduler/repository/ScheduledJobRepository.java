package com.example.scheduler.repository;

import com.example.scheduler.domain.ScheduledJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ScheduledJobRepository extends JpaRepository<ScheduledJob, UUID> {
}
