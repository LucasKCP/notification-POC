package com.notification.pipeline.sender;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notification.pipeline.delivery.DeliveryTask;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public abstract class AbstractStubSender {

    private final ObjectMapper objectMapper;

    protected SendResult sendStub(DeliveryTask task, String providerName) {
        String destination = task.getDestination().toLowerCase();
        if (destination.contains("invalid") || destination.contains("bounce")) {
            return new SendResult(
                    false,
                    false,
                    null,
                    "INVALID_DESTINATION",
                    providerName + " destination rejected by stub",
                    objectMapper.valueToTree(Map.of("provider", providerName, "mode", "permanent_failure"))
            );
        }

        if (destination.contains("retry") || destination.contains("throttle")) {
            return new SendResult(
                    false,
                    true,
                    null,
                    "TEMPORARY_PROVIDER_FAILURE",
                    providerName + " temporary retry requested by stub",
                    objectMapper.valueToTree(Map.of("provider", providerName, "mode", "retryable_failure"))
            );
        }

        return new SendResult(
                true,
                false,
                providerName + "-" + UUID.randomUUID(),
                null,
                null,
                objectMapper.valueToTree(Map.of("provider", providerName, "mode", "sent"))
        );
    }
}
