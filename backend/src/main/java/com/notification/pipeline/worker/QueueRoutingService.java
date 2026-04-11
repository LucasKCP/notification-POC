package com.notification.pipeline.worker;

import com.notification.pipeline.config.AppProperties;
import com.notification.pipeline.delivery.Channel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class QueueRoutingService {

    private final AppProperties appProperties;

    public String queueFor(Channel channel) {
        return switch (channel) {
            case PUSH -> appProperties.getQueues().getPushDelivery();
            case EMAIL -> appProperties.getQueues().getEmailDelivery();
            case SMS -> appProperties.getQueues().getSmsDelivery();
        };
    }
}
