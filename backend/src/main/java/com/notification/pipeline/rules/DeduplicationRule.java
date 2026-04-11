package com.notification.pipeline.rules;

import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DeduplicationRule implements NotificationRule {

    private final DeliveryTaskRepository deliveryTaskRepository;
    private final Clock clock;

    @Override
    public RuleDecision evaluate(NotificationRuleContext context) {
        boolean duplicateRecentlySent = deliveryTaskRepository
                .existsByTenantIdAndDeduplicationKeyAndStatusAndUpdatedAtGreaterThanEqual(
                        context.tenantId(),
                        context.deduplicationKey(),
                        DeliveryStatus.SENT,
                        OffsetDateTime.now(clock).minusMinutes(5)
                );
        if (!duplicateRecentlySent) {
            return RuleDecision.allow();
        }
        return RuleDecision.discard("DEDUPLICATED", "Exact message already sent in the last 5 minutes");
    }
}
