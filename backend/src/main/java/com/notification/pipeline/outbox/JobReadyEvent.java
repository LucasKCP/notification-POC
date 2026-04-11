package com.notification.pipeline.outbox;

public record JobReadyEvent(
        Long jobId,
        Long tenantId
) {
}
