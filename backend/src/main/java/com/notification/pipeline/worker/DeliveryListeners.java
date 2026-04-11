package com.notification.pipeline.worker;

import com.notification.pipeline.delivery.Channel;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
public class DeliveryListeners {

    private final DeliveryWorkerService deliveryWorkerService;

    @RabbitListener(queues = "${app.queues.push-delivery}")
    public void onPushTask(DeliveryTaskReadyEvent event) {
        deliveryWorkerService.process(event, Channel.PUSH);
    }

    @RabbitListener(queues = "${app.queues.email-delivery}")
    public void onEmailTask(DeliveryTaskReadyEvent event) {
        deliveryWorkerService.process(event, Channel.EMAIL);
    }

    @RabbitListener(queues = "${app.queues.sms-delivery}")
    public void onSmsTask(DeliveryTaskReadyEvent event) {
        deliveryWorkerService.process(event, Channel.SMS);
    }
}
