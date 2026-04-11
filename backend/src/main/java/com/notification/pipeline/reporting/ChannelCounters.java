package com.notification.pipeline.reporting;

import com.notification.pipeline.delivery.Channel;

public record ChannelCounters(
        Channel channel,
        long totalCount,
        long sentCount,
        long failedCount,
        long retryCount,
        long skippedCount,
        long delayedCount,
        long discardedCount
) {
}
