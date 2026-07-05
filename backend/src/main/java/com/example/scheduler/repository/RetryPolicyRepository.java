package com.example.scheduler.repository;

import com.example.scheduler.domain.RetryPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RetryPolicyRepository extends JpaRepository<RetryPolicy, UUID> {
}
