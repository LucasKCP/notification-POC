package com.notification.pipeline.rules;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.job.NotificationJob;
import com.notification.pipeline.recipient.RecipientChannelSuppression;
import com.notification.pipeline.recipient.RecipientChannelSuppressionRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalSuppressionRuleTest {

    @Test
    void skipsWhenRecipientIsSuppressed() {
        RecipientChannelSuppressionRepository repository = mock(RecipientChannelSuppressionRepository.class);
        RecipientChannelSuppression suppression = new RecipientChannelSuppression();
        suppression.setReason("Recipient unsubscribed");
        when(repository.findByTenantIdAndUserIdAndChannel(1L, "user-1", Channel.SMS))
                .thenReturn(Optional.of(suppression));

        GlobalSuppressionRule rule = new GlobalSuppressionRule(repository);
        RuleDecision decision = rule.evaluate(new NotificationRuleContext(
                1L,
                new NotificationJob(),
                "user-1",
                Channel.SMS,
                "+60111111111",
                "UTC",
                "dedup"
        ));

        assertThat(decision.action()).isEqualTo(RuleAction.SKIP);
        assertThat(decision.code()).isEqualTo("GLOBAL_SUPPRESSION");
    }
}
