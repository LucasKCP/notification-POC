package com.notification.pipeline.sender;

import com.fasterxml.jackson.databind.JsonNode;

public record SendResult(
        boolean success,
        boolean retryable,
        String providerMessageId,
        String errorCode,
        String errorMessage,
        JsonNode responsePayload
) {
}
