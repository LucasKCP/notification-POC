package com.notification.pipeline.rules;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.job.NotificationJob;

public record NotificationRuleContext(
        Long tenantId,
        NotificationJob job,
        String userId,
        Channel channel,
        String destination,
        String timeZone,
        String deduplicationKey
) {
}
