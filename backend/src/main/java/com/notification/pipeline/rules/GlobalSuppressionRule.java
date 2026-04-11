package com.notification.pipeline.rules;

import com.notification.pipeline.recipient.RecipientChannelSuppression;
import com.notification.pipeline.recipient.RecipientChannelSuppressionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GlobalSuppressionRule implements NotificationRule {

    private final RecipientChannelSuppressionRepository suppressionRepository;

    @Override
    public RuleDecision evaluate(NotificationRuleContext context) {
        RecipientChannelSuppression suppression = suppressionRepository
                .findByTenantIdAndUserIdAndChannel(context.tenantId(), context.userId(), context.channel())
                .orElse(null);
        if (suppression == null) {
            return RuleDecision.allow();
        }
        String reason = suppression.getReason();
        if (reason == null || reason.isBlank()) {
            reason = "Recipient unsubscribed";
        }
        return RuleDecision.skip("GLOBAL_SUPPRESSION", reason);
    }
}
