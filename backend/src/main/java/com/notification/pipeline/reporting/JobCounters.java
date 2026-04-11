package com.notification.pipeline.reporting;

public record JobCounters(
        Long jobId,
        long totalCount,
        long pendingCount,
        long processingCount,
        long sentCount,
        long failedCount,
        long retryCount,
        long skippedCount,
        long delayedCount,
        long discardedCount
) {
}
