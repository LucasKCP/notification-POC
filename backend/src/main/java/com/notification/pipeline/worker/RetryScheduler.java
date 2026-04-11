package com.notification.pipeline.worker;

import com.notification.pipeline.common.StructuredLogContext;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
public class RetryScheduler {

    private final DeliveryTaskRepository deliveryTaskRepository;
    private final RabbitTemplate rabbitTemplate;
    private final QueueRoutingService queueRoutingService;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.retry-delay-ms:20000}")
    public void republishDueRetries() {
        deliveryTaskRepository.findTop100ByStatusInAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
                List.of(DeliveryStatus.RETRY, DeliveryStatus.DELAYED),
                OffsetDateTime.now(clock)
        ).forEach(task -> {
            Long campaignId = task.getJob().getCampaign() == null ? null : task.getJob().getCampaign().getId();
            try (StructuredLogContext ignored = StructuredLogContext.open()
                    .put("correlationId", "task-" + task.getId())
                    .put("tenantId", task.getTenantId())
                    .put("campaignId", campaignId)
                    .put("notificationId", task.getId())
                    .put("retryCount", task.getRetryCount())
                    .put("status", task.getStatus())) {
                log.info("Republishing notification retry");
            }
            rabbitTemplate.convertAndSend(
                    "",
                    queueRoutingService.queueFor(task.getChannel()),
                    new DeliveryTaskReadyEvent(task.getId(), task.getJob().getId(), task.getTenantId(), task.getChannel())
            );
        });
    }
}
