package com.notification.pipeline.config;

import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Workers workers = new Workers();
    private Queues queues = new Queues();
    private Provider provider = new Provider();
    private Cors cors = new Cors();

    @Getter
    @Setter
    public static class Jwt {
        private String issuer;
        private String secret;
        private long expirationMinutes;
    }

    @Getter
    @Setter
    public static class Workers {
        private int recipientPageSize;
        private List<Integer> retryBackoffMinutes;
        private int outboxPublishBatchSize;
        private int dueJobBatchSize;
        private int retryBatchSize;
        private int deliveryPrefetch;
        private int deliveryConsumerConcurrency;
        private int deliveryConsumerMaxConcurrency;
    }

    @Getter
    @Setter
    public static class Queues {
        private String jobFanout;
        private String pushDelivery;
        private String emailDelivery;
        private String smsDelivery;
    }

    @Getter
    @Setter
    public static class Provider {
        private int latencyMinMs;
        private int latencyMaxMs;
        private double failureRate;
        private int rateLimitPerMinute;
    }

    @Getter
    @Setter
    public static class Cors {
        private List<String> allowedOrigins = List.of();
    }
}
