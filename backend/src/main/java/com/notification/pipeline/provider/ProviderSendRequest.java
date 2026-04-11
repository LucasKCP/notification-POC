package com.notification.pipeline.provider;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ProviderSendRequest(
        @NotBlank String destination,
        String provider,
        @NotNull JsonNode payload
) {
}
