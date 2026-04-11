package com.notification.pipeline.rules;

public interface NotificationRule {

    RuleDecision evaluate(NotificationRuleContext context);
}
