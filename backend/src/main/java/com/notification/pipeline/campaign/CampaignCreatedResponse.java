package com.notification.pipeline.campaign;

public record CampaignCreatedResponse(
        Long id,
        long recipientCount,
        boolean enqueued
) {
}
