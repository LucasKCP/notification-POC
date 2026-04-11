package com.notification.pipeline.provider;

import com.notification.pipeline.sender.SendResult;
import java.time.OffsetDateTime;

public record ProviderDispatchResult(
        String provider,
        SendResult sendResult,
        boolean rateLimited,
        int simulatedLatencyMs,
        OffsetDateTime loggedAt
) {
}
