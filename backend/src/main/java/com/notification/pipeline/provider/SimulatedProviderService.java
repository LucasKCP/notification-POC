package com.notification.pipeline.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.notification.pipeline.common.StructuredLogContext;
import com.notification.pipeline.config.AppProperties;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.sender.SendResult;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class SimulatedProviderService {

    private final ProviderDispatchLogRepository providerDispatchLogRepository;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final SensitiveDataMaskingService sensitiveDataMaskingService;
    private final Clock clock;

    private final Map<Channel, Deque<Instant>> recentDispatches = new ConcurrentHashMap<>();

    public ProviderDispatchResult send(Channel channel,
                                       Long tenantId,
                                       Long deliveryTaskId,
                                       String provider,
                                       String destination,
                                       JsonNode payload) {
        String resolvedProvider = resolveProvider(channel, provider);
        int latencyMs = nextLatencyMs();
        sleep(latencyMs);

        boolean rateLimited = !tryAcquire(channel);
        SendResult result = simulate(channel, resolvedProvider, destination, payload, rateLimited);
        OffsetDateTime loggedAt = persistLog(
                channel,
                tenantId,
                deliveryTaskId,
                resolvedProvider,
                destination,
                payload,
                result,
                rateLimited,
                latencyMs
        );

        try (StructuredLogContext ignored = StructuredLogContext.open()
                .put("tenantId", tenantId)
                .put("notificationId", deliveryTaskId)
                .put("status", result.success() ? "SENT" : result.retryable() ? "RETRY" : "FAILED")) {
            log.info("Simulated provider dispatch channel={} provider={} success={} rateLimited={}",
                    channel,
                    resolvedProvider,
                    result.success(),
                    rateLimited);
        }

        return new ProviderDispatchResult(resolvedProvider, result, rateLimited, latencyMs, loggedAt);
    }

    private SendResult simulate(Channel channel,
                                String provider,
                                String destination,
                                JsonNode payload,
                                boolean rateLimited) {
        String normalizedDestination = destination.toLowerCase();

        if (rateLimited) {
            return failure(
                    true,
                    "RATE_LIMITED",
                    provider + " rate limit reached for channel " + channel.name().toLowerCase(),
                    Map.of("provider", provider, "mode", "rate_limited")
            );
        }

        if (normalizedDestination.contains("invalid") || normalizedDestination.contains("bounce")) {
            return failure(
                    false,
                    "INVALID_DESTINATION",
                    provider + " destination rejected by simulation",
                    Map.of("provider", provider, "mode", "permanent_failure")
            );
        }

        if (normalizedDestination.contains("retry") || normalizedDestination.contains("throttle")) {
            return failure(
                    true,
                    "TEMPORARY_PROVIDER_FAILURE",
                    provider + " temporary retry requested by simulation",
                    Map.of("provider", provider, "mode", "retryable_failure")
            );
        }

        if (ThreadLocalRandom.current().nextDouble() < appProperties.getProvider().getFailureRate()) {
            return failure(
                    true,
                    "SIMULATED_PROVIDER_FAILURE",
                    provider + " simulated transient failure",
                    Map.of("provider", provider, "mode", "random_failure")
            );
        }

        return new SendResult(
                true,
                false,
                provider + "-" + UUID.randomUUID(),
                null,
                null,
                objectMapper.valueToTree(Map.of(
                        "provider", provider,
                        "mode", "sent",
                        "destination", destination,
                        "payload", payload
                ))
        );
    }

    private SendResult failure(boolean retryable, String errorCode, String errorMessage, Map<String, Object> response) {
        return new SendResult(
                false,
                retryable,
                null,
                errorCode,
                errorMessage,
                objectMapper.valueToTree(response)
        );
    }

    private OffsetDateTime persistLog(Channel channel,
                                      Long tenantId,
                                      Long deliveryTaskId,
                                      String provider,
                                      String destination,
                                      JsonNode payload,
                                      SendResult result,
                                      boolean rateLimited,
                                      int latencyMs) {
        ProviderDispatchLog log = new ProviderDispatchLog();
        log.setTenantId(tenantId);
        log.setDeliveryTaskId(deliveryTaskId);
        log.setChannel(channel);
        log.setProvider(provider);
        log.setDestination(sensitiveDataMaskingService.maskDestination(destination, provider));
        log.setRequestPayload(sensitiveDataMaskingService.maskPayload(payload));
        log.setResponsePayload(sensitiveDataMaskingService.maskPayload(result.responsePayload()));
        log.setSuccess(result.success());
        log.setRateLimited(rateLimited);
        log.setProviderMessageId(result.providerMessageId());
        log.setErrorCode(result.errorCode());
        log.setErrorMessage(result.errorMessage());
        log.setSimulatedLatencyMs(latencyMs);
        return providerDispatchLogRepository.save(log).getCreatedAt();
    }

    private boolean tryAcquire(Channel channel) {
        Deque<Instant> window = recentDispatches.computeIfAbsent(channel, key -> new ArrayDeque<>());
        Instant now = clock.instant();
        Instant cutoff = now.minusSeconds(60);
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst().isBefore(cutoff)) {
                window.removeFirst();
            }
            if (window.size() >= appProperties.getProvider().getRateLimitPerMinute()) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }

    private int nextLatencyMs() {
        int min = appProperties.getProvider().getLatencyMinMs();
        int max = Math.max(min, appProperties.getProvider().getLatencyMaxMs());
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private void sleep(int latencyMs) {
        try {
            Thread.sleep(latencyMs);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Provider simulation interrupted", exception);
        }
    }

    private String resolveProvider(Channel channel, String provider) {
        if (provider != null && !provider.isBlank()) {
            return provider;
        }
        return switch (channel) {
            case EMAIL -> "SIMULATED_EMAIL";
            case SMS -> "SIMULATED_SMS";
            case PUSH -> "SIMULATED_PUSH";
        };
    }
}
