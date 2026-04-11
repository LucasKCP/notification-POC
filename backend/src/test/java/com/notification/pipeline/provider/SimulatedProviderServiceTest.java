package com.notification.pipeline.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notification.pipeline.config.AppProperties;
import com.notification.pipeline.delivery.Channel;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SimulatedProviderServiceTest {

    private ProviderDispatchLogRepository providerDispatchLogRepository;
    private SimulatedProviderService simulatedProviderService;
    private ProviderDispatchLog lastSavedLog;

    @BeforeEach
    void setUp() {
        providerDispatchLogRepository = mock(ProviderDispatchLogRepository.class);
        when(providerDispatchLogRepository.save(any())).thenAnswer(invocation -> {
            ProviderDispatchLog log = invocation.getArgument(0);
            log.setCreatedAt(OffsetDateTime.parse("2026-04-09T00:00:00Z"));
            lastSavedLog = log;
            return log;
        });

        AppProperties appProperties = new AppProperties();
        appProperties.getProvider().setLatencyMinMs(0);
        appProperties.getProvider().setLatencyMaxMs(0);
        appProperties.getProvider().setFailureRate(0.0d);
        appProperties.getProvider().setRateLimitPerMinute(1);

        Clock clock = Clock.fixed(Instant.parse("2026-04-09T00:00:00Z"), ZoneOffset.UTC);
        simulatedProviderService = new SimulatedProviderService(
                providerDispatchLogRepository,
                appProperties,
                new ObjectMapper(),
                new SensitiveDataMaskingService(new ObjectMapper()),
                clock
        );
    }

    @Test
    void rateLimitsAfterConfiguredRequestsPerMinute() {
        ProviderDispatchResult first = simulatedProviderService.send(
                Channel.EMAIL,
                1L,
                null,
                null,
                "alice@example.com",
                new ObjectMapper().createObjectNode().put("body", "hello")
        );
        ProviderDispatchResult second = simulatedProviderService.send(
                Channel.EMAIL,
                1L,
                null,
                null,
                "bob@example.com",
                new ObjectMapper().createObjectNode().put("body", "hello")
        );

        assertThat(first.sendResult().success()).isTrue();
        assertThat(second.rateLimited()).isTrue();
        assertThat(second.sendResult().success()).isFalse();
        assertThat(second.sendResult().retryable()).isTrue();
        assertThat(second.sendResult().errorCode()).isEqualTo("RATE_LIMITED");
    }

    @Test
    void masksSensitiveDataBeforePersistingProviderLog() {
        simulatedProviderService.send(
                Channel.EMAIL,
                1L,
                44L,
                "SIMULATED_EMAIL",
                "alice@example.com",
                new ObjectMapper().createObjectNode()
                        .put("title", "Hello")
                        .put("body", "Top secret")
                        .put("token", "push-token-1234")
        );

        assertThat(lastSavedLog.getDestination()).isEqualTo("a***@example.com");
        assertThat(lastSavedLog.getRequestPayload().get("title").asText()).isEqualTo("[MASKED]");
        assertThat(lastSavedLog.getRequestPayload().get("body").asText()).isEqualTo("[MASKED]");
        assertThat(lastSavedLog.getRequestPayload().get("token").asText()).contains("***");
    }
}
