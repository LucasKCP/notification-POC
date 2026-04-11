package com.notification.pipeline.dto;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.job.AudienceType;
import com.notification.pipeline.job.JobStatus;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

public record JobDetailResponse(
        Long id,
        String campaignName,
        String title,
        String body,
        AudienceType audienceType,
        JobStatus status,
        OffsetDateTime scheduledAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        String requestedBy,
        Set<Channel> channels,
        long totalCount,
        long pendingCount,
        long processingCount,
        long sentCount,
        long failedCount,
        long retryCount,
        List<ChannelSummaryResponse> channelSummaries
) {
}
