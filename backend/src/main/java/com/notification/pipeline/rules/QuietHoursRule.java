package com.notification.pipeline.rules;

import com.notification.pipeline.delivery.Channel;
import java.time.Clock;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QuietHoursRule implements NotificationRule {

    private static final LocalTime QUIET_START = LocalTime.of(22, 0);
    private static final LocalTime QUIET_END = LocalTime.of(8, 0);

    private final Clock clock;

    @Override
    public RuleDecision evaluate(NotificationRuleContext context) {
        if (context.job().isTransactional()) {
            return RuleDecision.allow();
        }
        if (context.channel() != Channel.SMS && context.channel() != Channel.PUSH) {
            return RuleDecision.allow();
        }

        ZoneId zoneId = resolveZoneId(context.timeZone());
        ZonedDateTime localNow = ZonedDateTime.ofInstant(clock.instant(), zoneId);
        LocalTime localTime = localNow.toLocalTime();
        if (!isQuietHour(localTime)) {
            return RuleDecision.allow();
        }

        ZonedDateTime nextAllowed = localTime.isBefore(QUIET_END)
                ? localNow.with(QUIET_END)
                : localNow.plusDays(1).with(QUIET_END);
        return RuleDecision.delay(
                "QUIET_HOURS",
                "Outside quiet hours (" + zoneId + ")",
                nextAllowed.toOffsetDateTime()
        );
    }

    private boolean isQuietHour(LocalTime localTime) {
        return !localTime.isBefore(QUIET_START) || localTime.isBefore(QUIET_END);
    }

    private ZoneId resolveZoneId(String timeZone) {
        if (timeZone == null || timeZone.isBlank()) {
            return ZoneId.of("UTC");
        }
        try {
            return ZoneId.of(timeZone);
        } catch (Exception ignored) {
            return ZoneId.of("UTC");
        }
    }
}
