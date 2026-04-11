package com.notification.pipeline.sender;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.provider.SimulatedProviderService;
import org.springframework.stereotype.Component;

@Component
public class PushSender implements ChannelSender {

    private final SimulatedProviderService simulatedProviderService;

    public PushSender(SimulatedProviderService simulatedProviderService) {
        this.simulatedProviderService = simulatedProviderService;
    }

    @Override
    public Channel channel() {
        return Channel.PUSH;
    }

    @Override
    public SendResult send(DeliveryTask task) {
        return simulatedProviderService.send(
                Channel.PUSH,
                task.getTenantId(),
                task.getId(),
                task.getProvider(),
                task.getDestination(),
                task.getPayload()
        ).sendResult();
    }
}
