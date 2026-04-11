package com.notification.pipeline.rules;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.job.NotificationJob;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class QuietHoursRuleTest {

    @Test
    void delaysSmsDuringQuietHours() {
        QuietHoursRule rule = new QuietHoursRule(Clock.fixed(Instant.parse("2026-04-09T15:30:00Z"), ZoneOffset.UTC));
        NotificationJob job = new NotificationJob();
        job.setTransactional(false);

        RuleDecision decision = rule.evaluate(new NotificationRuleContext(
                1L,
                job,
                "user-1",
                Channel.SMS,
                "+60111111111",
                "Asia/Kuala_Lumpur",
                "dedup"
        ));

        assertThat(decision.action()).isEqualTo(RuleAction.DELAY);
        assertThat(decision.code()).isEqualTo("QUIET_HOURS");
        assertThat(decision.availableAt()).isEqualTo(java.time.OffsetDateTime.parse("2026-04-10T08:00:00+08:00"));
    }

    @Test
    void allowsTransactionalMessagesDuringQuietHours() {
        QuietHoursRule rule = new QuietHoursRule(Clock.fixed(Instant.parse("2026-04-09T15:30:00Z"), ZoneOffset.UTC));
        NotificationJob job = new NotificationJob();
        job.setTransactional(true);

        RuleDecision decision = rule.evaluate(new NotificationRuleContext(
                1L,
                job,
                "user-1",
                Channel.SMS,
                "+60111111111",
                "Asia/Kuala_Lumpur",
                "dedup"
        ));

        assertThat(decision.action()).isEqualTo(RuleAction.ALLOW);
    }
}
