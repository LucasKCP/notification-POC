package com.notification.pipeline.dto;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryStatus;
import java.time.OffsetDateTime;

public record DeliveryTaskResponse(
        Long id,
        String userId,
        Channel channel,
        String provider,
        String destination,
        DeliveryStatus status,
        int retryCount,
        String lastErrorCode,
        String lastErrorMessage,
        OffsetDateTime nextRetryAt,
        OffsetDateTime updatedAt
) {
}
