package com.notification.pipeline.rules;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.job.NotificationJob;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DeduplicationRuleTest {

    @Test
    void discardsWhenMatchingMessageWasRecentlySent() {
        DeliveryTaskRepository repository = mock(DeliveryTaskRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-04-09T00:10:00Z"), ZoneOffset.UTC);
        when(repository.existsByTenantIdAndDeduplicationKeyAndStatusAndUpdatedAtGreaterThanEqual(
                1L,
                "same-message",
                DeliveryStatus.SENT,
                OffsetDateTime.parse("2026-04-09T00:05:00Z")
        )).thenReturn(true);

        DeduplicationRule rule = new DeduplicationRule(repository, clock);
        RuleDecision decision = rule.evaluate(new NotificationRuleContext(
                1L,
                new NotificationJob(),
                "user-1",
                Channel.EMAIL,
                "alice@example.com",
                "UTC",
                "same-message"
        ));

        assertThat(decision.action()).isEqualTo(RuleAction.DISCARD);
        assertThat(decision.code()).isEqualTo("DEDUPLICATED");
    }
}
