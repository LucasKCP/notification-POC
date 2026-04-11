package com.notification.pipeline.rules;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RuleEngineService {

    private final List<NotificationRule> rules;

    public RuleDecision evaluate(NotificationRuleContext context) {
        for (NotificationRule rule : rules) {
            RuleDecision decision = rule.evaluate(context);
            if (decision.action() != RuleAction.ALLOW) {
                return decision;
            }
        }
        return RuleDecision.allow();
    }
}
