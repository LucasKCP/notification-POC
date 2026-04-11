package com.notification.pipeline.job;

public enum JobStatus {
    QUEUED,
    FANOUT_PENDING,
    FANOUT_IN_PROGRESS,
    DELIVERING,
    COMPLETED,
    PARTIALLY_FAILED,
    FAILED
}
