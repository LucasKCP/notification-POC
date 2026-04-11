package com.notification.pipeline.campaign;

public record RetryFailuresResponse(
        Long campaignId,
        int requeuedCount
) {
}
