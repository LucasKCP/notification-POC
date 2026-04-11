package com.notification.pipeline.dto;

import com.notification.pipeline.delivery.Channel;

public record ChannelSummaryResponse(
        Channel channel,
        long totalCount,
        long sentCount,
        long failedCount,
        long retryCount
) {
}
