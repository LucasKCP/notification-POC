package com.notification.pipeline.dto;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.job.JobStatus;
import java.time.OffsetDateTime;
import java.util.Set;

public record JobSummaryResponse(
        Long id,
        String campaignName,
        String title,
        JobStatus status,
        OffsetDateTime scheduledAt,
        OffsetDateTime createdAt,
        Set<Channel> channels,
        long totalCount,
        long sentCount,
        long failedCount,
        long retryCount
) {
}
