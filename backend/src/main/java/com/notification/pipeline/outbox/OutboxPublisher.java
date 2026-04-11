package com.notification.pipeline.outbox;

import com.notification.pipeline.common.StructuredLogContext;
import com.notification.pipeline.config.AppProperties;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final AppProperties appProperties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.outbox-publisher-delay-ms:5000}")
    @Transactional
    public void publishPendingEvents() {
        outboxEventRepository.findReadyToPublish(
                OffsetDateTime.now(clock),
                PageRequest.of(0, appProperties.getWorkers().getOutboxPublishBatchSize())
        ).forEach(this::publish);
    }

    private void publish(OutboxEvent event) {
        try {
            CorrelationData correlationData = new CorrelationData(event.getId().toString());
            rabbitTemplate.convertAndSend(
                    "",
                    appProperties.getQueues().getJobFanout(),
                    event.getPayload(),
                    correlationData
            );
            CorrelationData.Confirm confirm = correlationData.getFuture().get(5, TimeUnit.SECONDS);
            if (confirm.isAck()) {
                event.setStatus(OutboxStatus.PUBLISHED);
                event.setPublishedAt(OffsetDateTime.now(clock));
            } else {
                event.setStatus(OutboxStatus.FAILED);
                try (StructuredLogContext ignored = StructuredLogContext.open()
                        .put("correlationId", "outbox-" + event.getId())
                        .put("tenantId", event.getTenantId())
                        .put("notificationId", event.getAggregateId())
                        .put("status", event.getStatus())) {
                    log.warn("Outbox publish nack for eventId={}", event.getId());
                }
            }
        } catch (Exception exception) {
            event.setStatus(OutboxStatus.FAILED);
            try (StructuredLogContext ignored = StructuredLogContext.open()
                    .put("correlationId", "outbox-" + event.getId())
                    .put("tenantId", event.getTenantId())
                    .put("notificationId", event.getAggregateId())
                    .put("status", event.getStatus())) {
                log.error("Failed to publish outbox eventId={}", event.getId(), exception);
            }
        }
    }
}
