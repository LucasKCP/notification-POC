package com.notification.pipeline.sender;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.provider.SimulatedProviderService;
import org.springframework.stereotype.Component;

@Component
public class SmsSender implements ChannelSender {

    private final SimulatedProviderService simulatedProviderService;

    public SmsSender(SimulatedProviderService simulatedProviderService) {
        this.simulatedProviderService = simulatedProviderService;
    }

    @Override
    public Channel channel() {
        return Channel.SMS;
    }

    @Override
    public SendResult send(DeliveryTask task) {
        return simulatedProviderService.send(
                Channel.SMS,
                task.getTenantId(),
                task.getId(),
                task.getProvider(),
                task.getDestination(),
                task.getPayload()
        ).sendResult();
    }
}
