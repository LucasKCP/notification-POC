package com.notification.pipeline.worker;

import com.notification.pipeline.delivery.Channel;

public record DeliveryTaskReadyEvent(
        Long taskId,
        Long jobId,
        Long tenantId,
        Channel channel
) {
}
