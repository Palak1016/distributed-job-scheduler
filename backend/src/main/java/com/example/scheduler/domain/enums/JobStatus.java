package com.example.scheduler.domain.enums;

public enum JobStatus {
    QUEUED,
    SCHEDULED,
    CLAIMED,
    RUNNING,
    COMPLETED,
    FAILED,
    DEAD_LETTERED,
    CANCELLED
}
