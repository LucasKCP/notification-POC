package com.notification.pipeline.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.notification.pipeline.auth.AdminUser;
import com.notification.pipeline.auth.AdminUserRepository;
import com.notification.pipeline.auth.AuthenticatedAdmin;
import com.notification.pipeline.common.StructuredLogContext;
import com.notification.pipeline.common.TenantContext;
import com.notification.pipeline.dto.CreateJobRequest;
import com.notification.pipeline.outbox.JobReadyEvent;
import com.notification.pipeline.outbox.OutboxEvent;
import com.notification.pipeline.outbox.OutboxEventRepository;
import com.notification.pipeline.outbox.OutboxEventType;
import com.notification.pipeline.outbox.OutboxStatus;
import com.notification.pipeline.recipient.DeviceTokenRepository;
import com.notification.pipeline.recipient.DeviceTokenStatus;
import com.notification.pipeline.recipient.RecipientContact;
import com.notification.pipeline.recipient.RecipientContactRepository;
import com.notification.pipeline.recipient.RecipientStatus;
import com.notification.pipeline.tenant.TenantQuotaService;
import com.notification.pipeline.tenant.Tenant;
import com.notification.pipeline.tenant.TenantRepository;
import jakarta.persistence.EntityNotFoundException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationJobService {

    private final NotificationJobRepository notificationJobRepository;
    private final TenantRepository tenantRepository;
    private final AdminUserRepository adminUserRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final RecipientContactRepository recipientContactRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final TenantQuotaService tenantQuotaService;
    private final TenantContext tenantContext;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional
    public Long createJob(CreateJobRequest request, AuthenticatedAdmin admin) {
        Long tenantId = tenantContext.requireTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Tenant not found"));
        AdminUser requestedBy = adminUserRepository.findById(admin.adminUserId())
                .orElseThrow(() -> new EntityNotFoundException("Admin not found"));

        NotificationJob job = new NotificationJob();
        job.setTenant(tenant);
        job.setCampaignName(request.campaignName());
        job.setTitle(request.title());
        job.setBody(request.body());
        job.setTransactional(request.transactional());
        job.setScheduledAt(request.scheduledAt());
        job.setAudienceType(AudienceType.ALL_ACTIVE);
        job.setAudienceFilter(request.audienceFilter());
        job.setRequestedBy(requestedBy);

        tenantQuotaService.assertWithinLimits(tenant, projectedMessageCount(tenantId, request.channels()));

        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean readyNow = !request.scheduledAt().isAfter(now);
        job.setStatus(readyNow ? JobStatus.FANOUT_PENDING : JobStatus.QUEUED);
        request.channels().forEach(job::addChannel);

        NotificationJob saved = notificationJobRepository.save(job);

        if (readyNow) {
            enqueueJobReady(saved, now);
        }

        try (StructuredLogContext ignored = StructuredLogContext.open()
                .put("tenantId", tenantId)
                .put("campaignId", saved.getCampaign() == null ? null : saved.getCampaign().getId())
                .put("notificationId", saved.getId())
                .put("status", saved.getStatus())) {
            log.info("Notification job created");
        }

        return saved.getId();
    }

    private long projectedMessageCount(Long tenantId, Set<com.notification.pipeline.delivery.Channel> channels) {
        List<RecipientContact> recipients = recipientContactRepository.findByTenant_IdAndStatus(tenantId, RecipientStatus.ACTIVE);
        Set<String> pushUsers = deviceTokenRepository.findByTenant_IdAndStatus(tenantId, DeviceTokenStatus.ACTIVE)
                .stream()
                .map(token -> token.getUserId())
                .collect(java.util.stream.Collectors.toSet());

        long count = 0;
        for (RecipientContact recipient : recipients) {
            if (channels.contains(com.notification.pipeline.delivery.Channel.EMAIL)
                    && recipient.isEmailOptIn()
                    && hasText(recipient.getEmail())) {
                count++;
            }
            if (channels.contains(com.notification.pipeline.delivery.Channel.SMS)
                    && recipient.isSmsOptIn()
                    && hasText(recipient.getMobileNo())) {
                count++;
            }
            if (channels.contains(com.notification.pipeline.delivery.Channel.PUSH)
                    && recipient.isPushOptIn()
                    && pushUsers.contains(recipient.getUserId())) {
                count++;
            }
        }
        return count;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public void enqueueJobReady(NotificationJob job, OffsetDateTime availableAt) {
        outboxEventRepository.save(jobReadyOutbox(job, availableAt));
    }

    public OutboxEvent jobReadyOutbox(NotificationJob job, OffsetDateTime availableAt) {
        OutboxEvent event = new OutboxEvent();
        event.setAggregateType("NOTIFICATION_JOB");
        event.setAggregateId(String.valueOf(job.getId()));
        event.setTenantId(job.getTenant().getId());
        event.setEventType(OutboxEventType.NOTIFICATION_JOB_READY);
        event.setPayload(objectMapper.valueToTree(new JobReadyEvent(job.getId(), job.getTenant().getId())));
        event.setStatus(OutboxStatus.NEW);
        event.setAvailableAt(availableAt);
        return event;
    }
}
