package com.notification.pipeline.sender;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryTask;

public interface ChannelSender {

    Channel channel();

    SendResult send(DeliveryTask task);
}
