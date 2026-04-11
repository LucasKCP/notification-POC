package com.notification.pipeline.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.notification.pipeline.delivery.Channel;
import java.time.OffsetDateTime;

public record ProviderSendResponse(
        Channel channel,
        String provider,
        boolean success,
        boolean retryable,
        boolean rateLimited,
        String providerMessageId,
        String errorCode,
        String errorMessage,
        int simulatedLatencyMs,
        OffsetDateTime loggedAt,
        JsonNode responsePayload
) {
}
