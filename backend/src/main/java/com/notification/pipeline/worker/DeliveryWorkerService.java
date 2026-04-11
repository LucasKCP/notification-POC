package com.notification.pipeline.worker;

import com.notification.pipeline.config.AppProperties;
import com.notification.pipeline.common.StructuredLogContext;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryAttempt;
import com.notification.pipeline.delivery.DeliveryAttemptRepository;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.job.JobStatusAggregatorService;
import com.notification.pipeline.sender.SendResult;
import com.notification.pipeline.sender.SenderRegistry;
import jakarta.persistence.EntityNotFoundException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class DeliveryWorkerService {

    private final DeliveryTaskRepository deliveryTaskRepository;
    private final DeliveryAttemptRepository deliveryAttemptRepository;
    private final SenderRegistry senderRegistry;
    private final AppProperties appProperties;
    private final JobStatusAggregatorService jobStatusAggregatorService;
    private final Clock clock;

    @Transactional
    public void process(DeliveryTaskReadyEvent event, Channel expectedChannel) {
        DeliveryTask task = deliveryTaskRepository.findByIdForUpdate(event.taskId())
                .orElseThrow(() -> new EntityNotFoundException("Delivery task not found"));
        Long campaignId = task.getJob().getCampaign() == null ? null : task.getJob().getCampaign().getId();

        if (task.getChannel() != expectedChannel) {
            throw new IllegalArgumentException("Task channel does not match listener channel");
        }

        if (task.getStatus() == DeliveryStatus.SENT
                || task.getStatus() == DeliveryStatus.FAILED
                || task.getStatus() == DeliveryStatus.SKIPPED
                || task.getStatus() == DeliveryStatus.DISCARDED
                || task.getStatus() == DeliveryStatus.PROCESSING) {
            return;
        }
        if (task.getStatus() == DeliveryStatus.DELAYED
                && task.getNextRetryAt() != null
                && task.getNextRetryAt().isAfter(OffsetDateTime.now(clock))) {
            return;
        }

        try (StructuredLogContext ignored = StructuredLogContext.open()
                .put("correlationId", "task-" + task.getId())
                .put("tenantId", task.getTenantId())
                .put("campaignId", campaignId)
                .put("notificationId", task.getId())
                .put("retryCount", task.getRetryCount())
                .put("status", task.getStatus())) {
            log.info("Starting notification delivery");
        }

        task.setStatus(DeliveryStatus.PROCESSING);
        task.setLockedAt(OffsetDateTime.now(clock));

        SendResult result = senderRegistry.get(expectedChannel).send(task);
        DeliveryAttempt attempt = new DeliveryAttempt();
        attempt.setTask(task);
        attempt.setTenantId(task.getTenantId());
        attempt.setAttemptNo(task.getRetryCount() + 1);
        attempt.setProviderMessageId(result.providerMessageId());
        attempt.setSuccess(result.success());
        attempt.setRetryable(result.retryable());
        attempt.setResponsePayload(result.responsePayload());
        attempt.setErrorCode(result.errorCode());
        attempt.setErrorMessage(result.errorMessage());
        attempt.setAttemptedAt(OffsetDateTime.now(clock));
        deliveryAttemptRepository.save(attempt);

        if (result.success()) {
            task.setStatus(DeliveryStatus.SENT);
            task.setLastErrorCode(null);
            task.setLastErrorMessage(null);
            task.setNextRetryAt(null);
        } else if (result.retryable() && task.getRetryCount() < task.getMaxRetryCount()) {
            int retryAttempt = task.getRetryCount() + 1;
            task.setStatus(DeliveryStatus.RETRY);
            task.setRetryCount(retryAttempt);
            task.setLastErrorCode(result.errorCode());
            task.setLastErrorMessage(result.errorMessage());
            task.setNextRetryAt(OffsetDateTime.now(clock).plusMinutes(backoffMinutes(retryAttempt)));
        } else {
            task.setStatus(DeliveryStatus.FAILED);
            task.setLastErrorCode(result.errorCode());
            task.setLastErrorMessage(result.errorMessage());
            task.setNextRetryAt(null);
        }

        jobStatusAggregatorService.refreshJobStatus(task.getJob().getId());
        try (StructuredLogContext ignored = StructuredLogContext.open()
                .put("correlationId", "task-" + task.getId())
                .put("tenantId", task.getTenantId())
                .put("campaignId", campaignId)
                .put("notificationId", task.getId())
                .put("retryCount", task.getRetryCount())
                .put("status", task.getStatus())) {
            log.info("Completed notification delivery with provider={} success={} retryable={}",
                    task.getProvider(),
                    result.success(),
                    result.retryable());
        }
    }

    private int backoffMinutes(int retryAttempt) {
        List<Integer> backoff = appProperties.getWorkers().getRetryBackoffMinutes();
        return backoff.get(Math.min(retryAttempt - 1, backoff.size() - 1));
    }
}
