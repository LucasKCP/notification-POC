package com.notification.pipeline.rules;

import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.job.NotificationJob;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

@Service
public class DeduplicationKeyService {

    public String create(NotificationJob job, String userId, Channel channel, String destination) {
        String raw = String.join("|",
                channel.name(),
                userId,
                destination,
                safe(job.getTitle()),
                safe(job.getBody()));
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
