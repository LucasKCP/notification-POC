package com.notification.pipeline.worker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.notification.pipeline.campaign.CampaignRecipient;
import com.notification.pipeline.campaign.CampaignRecipientRepository;
import com.notification.pipeline.common.StructuredLogContext;
import com.notification.pipeline.config.AppProperties;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.job.AudienceType;
import com.notification.pipeline.job.JobStatus;
import com.notification.pipeline.job.JobStatusAggregatorService;
import com.notification.pipeline.job.NotificationJob;
import com.notification.pipeline.job.NotificationJobChannel;
import com.notification.pipeline.job.NotificationJobRepository;
import com.notification.pipeline.outbox.JobReadyEvent;
import com.notification.pipeline.recipient.DeviceToken;
import com.notification.pipeline.recipient.DeviceTokenRepository;
import com.notification.pipeline.recipient.DeviceTokenStatus;
import com.notification.pipeline.recipient.RecipientContact;
import com.notification.pipeline.recipient.RecipientContactRepository;
import com.notification.pipeline.recipient.RecipientStatus;
import com.notification.pipeline.rules.DeduplicationKeyService;
import com.notification.pipeline.rules.NotificationRuleContext;
import com.notification.pipeline.rules.RuleAction;
import com.notification.pipeline.rules.RuleDecision;
import com.notification.pipeline.rules.RuleEngineService;
import jakarta.persistence.EntityNotFoundException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
public class FanOutConsumer {

    private final NotificationJobRepository notificationJobRepository;
    private final CampaignRecipientRepository campaignRecipientRepository;
    private final RecipientContactRepository recipientContactRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final DeliveryTaskRepository deliveryTaskRepository;
    private final RabbitTemplate rabbitTemplate;
    private final QueueRoutingService queueRoutingService;
    private final AppProperties appProperties;
    private final JobStatusAggregatorService jobStatusAggregatorService;
    private final RuleEngineService ruleEngineService;
    private final DeduplicationKeyService deduplicationKeyService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = "${app.queues.job-fanout}")
    @Transactional
    public void onJobReady(JobReadyEvent event) {
        NotificationJob job = notificationJobRepository.findById(event.jobId())
                .orElseThrow(() -> new EntityNotFoundException("Job not found"));
        Long campaignId = job.getCampaign() == null ? null : job.getCampaign().getId();

        if (job.getStatus() != JobStatus.FANOUT_PENDING && job.getStatus() != JobStatus.FANOUT_IN_PROGRESS) {
            try (StructuredLogContext ignored = StructuredLogContext.open()
                    .put("correlationId", "job-" + job.getId())
                    .put("tenantId", event.tenantId())
                    .put("campaignId", campaignId)
                    .put("notificationId", job.getId())
                    .put("status", job.getStatus())) {
                log.info("Skipping fan-out because notification job is not ready");
            }
            return;
        }

        job.setStatus(JobStatus.FANOUT_IN_PROGRESS);
        Set<Channel> requestedChannels = job.getChannels().stream()
                .map(NotificationJobChannel::getChannel)
                .collect(Collectors.toSet());

        long persistedTasks = 0;
        long queuedTasks = 0;
        long duplicateTasks = 0;
        int pageNumber = 0;
        while (true) {
            TaskBatch batch = buildTaskBatch(job, event.tenantId(), requestedChannels, pageNumber);
            if (batch.tasks().isEmpty()) {
                break;
            }

            BatchDeduplicationResult deduplicationResult = deduplicate(job.getId(), batch.tasks());
            List<DeliveryTask> tasks = deduplicationResult.tasks();
            duplicateTasks += deduplicationResult.skippedDuplicates();
            if (!tasks.isEmpty()) {
                deliveryTaskRepository.saveAll(tasks);
                deliveryTaskRepository.flush();
                tasks.stream()
                        .filter(task -> task.getStatus() == DeliveryStatus.PENDING)
                        .forEach(task -> rabbitTemplate.convertAndSend(
                                "",
                                queueRoutingService.queueFor(task.getChannel()),
                                new DeliveryTaskReadyEvent(task.getId(), job.getId(), job.getTenant().getId(), task.getChannel())
                        ));
                persistedTasks += tasks.size();
                queuedTasks += tasks.stream().filter(task -> task.getStatus() == DeliveryStatus.PENDING).count();
            }

            if (!batch.hasNext()) {
                break;
            }
            pageNumber++;
        }

        jobStatusAggregatorService.refreshJobStatus(job.getId());
        try (StructuredLogContext ignored = StructuredLogContext.open()
                .put("correlationId", "job-" + job.getId())
                .put("tenantId", event.tenantId())
                .put("campaignId", campaignId)
                .put("notificationId", job.getId())
                .put("status", job.getStatus())) {
            log.info("Completed fan-out with persistedTaskCount={} queuedTaskCount={} duplicateTaskCount={}",
                    persistedTasks,
                    queuedTasks,
                    duplicateTasks);
        }
    }

    private TaskBatch buildTaskBatch(NotificationJob job,
                                     Long tenantId,
                                     Set<Channel> requestedChannels,
                                     int pageNumber) {
        if (job.getAudienceType() == AudienceType.CSV_UPLOAD) {
            if (job.getCampaign() == null) {
                return new TaskBatch(List.of(), false);
            }
            Page<CampaignRecipient> recipients = campaignRecipientRepository.findByCampaign_IdAndTenantIdAndStatus(
                    job.getCampaign().getId(),
                    tenantId,
                    RecipientStatus.ACTIVE,
                    PageRequest.of(pageNumber, appProperties.getWorkers().getRecipientPageSize())
            );
            return new TaskBatch(
                    recipients.getContent().stream()
                            .flatMap(recipient -> buildTasks(job, recipient, requestedChannels).stream())
                            .toList(),
                    recipients.hasNext()
            );
        }

        Page<RecipientContact> recipients = recipientContactRepository.findByTenant_IdAndStatus(
                tenantId,
                RecipientStatus.ACTIVE,
                PageRequest.of(pageNumber, appProperties.getWorkers().getRecipientPageSize())
        );
        Map<String, List<DeviceToken>> tokensByUserId = tokensByUserId(tenantId, recipients.getContent());
        return new TaskBatch(
                recipients.getContent().stream()
                        .flatMap(recipient -> buildTasks(job, recipient, requestedChannels, tokensByUserId).stream())
                        .toList(),
                recipients.hasNext()
        );
    }

    private Map<String, List<DeviceToken>> tokensByUserId(Long tenantId, List<RecipientContact> recipients) {
        List<String> userIds = recipients.stream().map(RecipientContact::getUserId).toList();
        return deviceTokenRepository.findByTenant_IdAndUserIdInAndStatus(tenantId, userIds, DeviceTokenStatus.ACTIVE)
                .stream()
                .collect(Collectors.groupingBy(DeviceToken::getUserId, LinkedHashMap::new, Collectors.toList()));
    }

    private List<DeliveryTask> buildTasks(NotificationJob job,
                                          RecipientContact recipient,
                                          Set<Channel> requestedChannels,
                                          Map<String, List<DeviceToken>> tokensByUserId) {
        List<DeliveryTask> tasks = new ArrayList<>();
        if (requestedChannels.contains(Channel.EMAIL) && recipient.isEmailOptIn() && hasText(recipient.getEmail())) {
            tasks.add(taskFor(job,
                    recipient.getUserId(),
                    recipient.getTimeZone(),
                    Channel.EMAIL,
                    "STUB_EMAIL",
                    recipient.getEmail(),
                    objectMapper.valueToTree(Map.of("title", job.getTitle(), "body", job.getBody()))));
        }
        if (requestedChannels.contains(Channel.SMS) && recipient.isSmsOptIn() && hasText(recipient.getMobileNo())) {
            tasks.add(taskFor(job,
                    recipient.getUserId(),
                    recipient.getTimeZone(),
                    Channel.SMS,
                    "STUB_SMS",
                    recipient.getMobileNo(),
                    objectMapper.valueToTree(Map.of("title", job.getTitle(), "body", job.getBody()))));
        }
        List<DeviceToken> tokens = tokensByUserId.getOrDefault(recipient.getUserId(), List.of());
        if (requestedChannels.contains(Channel.PUSH) && recipient.isPushOptIn() && !tokens.isEmpty()) {
            List<String> tokenValues = tokens.stream().map(DeviceToken::getToken).toList();
            tasks.add(taskFor(job,
                    recipient.getUserId(),
                    recipient.getTimeZone(),
                    Channel.PUSH,
                    tokens.getFirst().getProvider(),
                    tokenValues.getFirst(),
                    objectMapper.valueToTree(Map.of("title", job.getTitle(), "body", job.getBody(), "tokens", tokenValues))));
        }
        return tasks;
    }

    private List<DeliveryTask> buildTasks(NotificationJob job,
                                          CampaignRecipient recipient,
                                          Set<Channel> requestedChannels) {
        List<DeliveryTask> tasks = new ArrayList<>();
        if (requestedChannels.contains(Channel.EMAIL) && recipient.isEmailOptIn() && hasText(recipient.getEmail())) {
            tasks.add(taskFor(job,
                    recipient.getUserId(),
                    recipient.getTimeZone(),
                    Channel.EMAIL,
                    "SIMULATED_EMAIL",
                    recipient.getEmail(),
                    objectMapper.valueToTree(Map.of("title", job.getTitle(), "body", job.getBody()))));
        }
        if (requestedChannels.contains(Channel.SMS) && recipient.isSmsOptIn() && hasText(recipient.getMobileNo())) {
            tasks.add(taskFor(job,
                    recipient.getUserId(),
                    recipient.getTimeZone(),
                    Channel.SMS,
                    "SIMULATED_SMS",
                    recipient.getMobileNo(),
                    objectMapper.valueToTree(Map.of("title", job.getTitle(), "body", job.getBody()))));
        }
        if (requestedChannels.contains(Channel.PUSH) && recipient.isPushOptIn() && hasText(recipient.getPushToken())) {
            tasks.add(taskFor(job,
                    recipient.getUserId(),
                    recipient.getTimeZone(),
                    Channel.PUSH,
                    hasText(recipient.getPushProvider()) ? recipient.getPushProvider() : "SIMULATED_PUSH",
                    recipient.getPushToken(),
                    objectMapper.valueToTree(Map.of("title", job.getTitle(), "body", job.getBody(), "token", recipient.getPushToken()))));
        }
        return tasks;
    }

    private DeliveryTask taskFor(NotificationJob job,
                                 String userId,
                                 String timeZone,
                                 Channel channel,
                                 String provider,
                                 String destination,
                                 JsonNode payload) {
        String deduplicationKey = deduplicationKeyService.create(job, userId, channel, destination);
        RuleDecision decision = ruleEngineService.evaluate(new NotificationRuleContext(
                job.getTenant().getId(),
                job,
                userId,
                channel,
                destination,
                timeZone,
                deduplicationKey
        ));

        DeliveryTask task = new DeliveryTask();
        task.setJob(job);
        task.setTenantId(job.getTenant().getId());
        task.setUserId(userId);
        task.setChannel(channel);
        task.setProvider(provider);
        task.setDestination(destination);
        task.setPayload(payload);
        task.setDeduplicationKey(deduplicationKey);
        task.setRetryCount(0);
        task.setMaxRetryCount(3);
        task.setLockedAt(null);
        task.setIdempotencyKey(job.getId() + ":" + userId + ":" + channel.name());
        applyDecision(task, decision);
        return task;
    }

    private void applyDecision(DeliveryTask task, RuleDecision decision) {
        task.setNextRetryAt(null);
        task.setLastErrorCode(decision.code());
        task.setLastErrorMessage(decision.reason());
        if (decision.action() == RuleAction.ALLOW) {
            task.setStatus(DeliveryStatus.PENDING);
            task.setLastErrorCode(null);
            task.setLastErrorMessage(null);
            return;
        }
        if (decision.action() == RuleAction.SKIP) {
            task.setStatus(DeliveryStatus.SKIPPED);
            return;
        }
        if (decision.action() == RuleAction.DELAY) {
            task.setStatus(DeliveryStatus.DELAYED);
            task.setNextRetryAt(decision.availableAt());
            return;
        }
        task.setStatus(DeliveryStatus.DISCARDED);
    }

    private BatchDeduplicationResult deduplicate(Long jobId, List<DeliveryTask> tasks) {
        if (tasks.isEmpty()) {
            return new BatchDeduplicationResult(List.of(), 0);
        }
        Set<String> idempotencyKeys = tasks.stream()
                .map(DeliveryTask::getIdempotencyKey)
                .collect(Collectors.toSet());
        Set<String> existingKeys = deliveryTaskRepository.findExistingIdempotencyKeys(jobId, idempotencyKeys);
        List<DeliveryTask> deduplicated = tasks.stream()
                .filter(task -> !existingKeys.contains(task.getIdempotencyKey()))
                .toList();
        return new BatchDeduplicationResult(deduplicated, tasks.size() - deduplicated.size());
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private record TaskBatch(List<DeliveryTask> tasks, boolean hasNext) {
    }

    private record BatchDeduplicationResult(List<DeliveryTask> tasks, long skippedDuplicates) {
    }
}
