package com.notification.pipeline.rules;

import java.time.OffsetDateTime;

public record RuleDecision(
        RuleAction action,
        String code,
        String reason,
        OffsetDateTime availableAt
) {
    public static RuleDecision allow() {
        return new RuleDecision(RuleAction.ALLOW, null, null, null);
    }

    public static RuleDecision skip(String code, String reason) {
        return new RuleDecision(RuleAction.SKIP, code, reason, null);
    }

    public static RuleDecision delay(String code, String reason, OffsetDateTime availableAt) {
        return new RuleDecision(RuleAction.DELAY, code, reason, availableAt);
    }

    public static RuleDecision discard(String code, String reason) {
        return new RuleDecision(RuleAction.DISCARD, code, reason, null);
    }
}
