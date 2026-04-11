package com.notification.pipeline.sender;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.provider.SimulatedProviderService;
import org.springframework.stereotype.Component;

@Component
public class EmailSender implements ChannelSender {

    private final SimulatedProviderService simulatedProviderService;

    public EmailSender(SimulatedProviderService simulatedProviderService) {
        this.simulatedProviderService = simulatedProviderService;
    }

    @Override
    public Channel channel() {
        return Channel.EMAIL;
    }

    @Override
    public SendResult send(DeliveryTask task) {
        return simulatedProviderService.send(
                Channel.EMAIL,
                task.getTenantId(),
                task.getId(),
                task.getProvider(),
                task.getDestination(),
                task.getPayload()
        ).sendResult();
    }
}
