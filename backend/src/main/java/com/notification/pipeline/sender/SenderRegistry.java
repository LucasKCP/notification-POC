package com.notification.pipeline.sender;

import com.notification.pipeline.delivery.Channel;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SenderRegistry {

    private final Map<Channel, ChannelSender> senders = new EnumMap<>(Channel.class);

    public SenderRegistry(List<ChannelSender> senderList) {
        senderList.forEach(sender -> senders.put(sender.channel(), sender));
    }

    public ChannelSender get(Channel channel) {
        ChannelSender sender = senders.get(channel);
        if (sender == null) {
            throw new IllegalArgumentException("No sender configured for channel " + channel);
        }
        return sender;
    }
}
