package com.notification.pipeline.campaign;

import com.notification.pipeline.auth.AdminUser;
import com.notification.pipeline.auth.AdminUserRepository;
import com.notification.pipeline.auth.AuthenticatedAdmin;
import com.notification.pipeline.common.StructuredLogContext;
import com.notification.pipeline.common.TenantContext;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.job.AudienceType;
import com.notification.pipeline.job.JobStatusAggregatorService;
import com.notification.pipeline.job.NotificationJob;
import com.notification.pipeline.job.NotificationJobRepository;
import com.notification.pipeline.job.NotificationJobService;
import com.notification.pipeline.job.JobStatus;
import com.notification.pipeline.recipient.RecipientStatus;
import com.notification.pipeline.tenant.Tenant;
import com.notification.pipeline.tenant.TenantQuotaService;
import com.notification.pipeline.tenant.TenantRepository;
import com.notification.pipeline.worker.DeliveryTaskReadyEvent;
import com.notification.pipeline.worker.QueueRoutingService;
import jakarta.persistence.EntityNotFoundException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Slf4j
@RequiredArgsConstructor
public class CampaignService {

    private static final String DEFAULT_PUSH_PROVIDER = "SIMULATED_PUSH";

    private final CampaignRepository campaignRepository;
    private final NotificationJobRepository notificationJobRepository;
    private final TenantRepository tenantRepository;
    private final AdminUserRepository adminUserRepository;
    private final CampaignRecipientRepository campaignRecipientRepository;
    private final DeliveryTaskRepository deliveryTaskRepository;
    private final NotificationJobService notificationJobService;
    private final JobStatusAggregatorService jobStatusAggregatorService;
    private final RabbitTemplate rabbitTemplate;
    private final QueueRoutingService queueRoutingService;
    private final TenantQuotaService tenantQuotaService;
    private final TenantContext tenantContext;
    private final Clock clock;

    @Transactional
    public CampaignCreatedResponse createCampaign(CreateCampaignRequest request,
                                                  MultipartFile file,
                                                  AuthenticatedAdmin admin) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("CSV file is required");
        }

        Long tenantId = tenantContext.requireTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Tenant not found"));
        AdminUser requestedBy = adminUserRepository.findById(admin.adminUserId())
                .orElseThrow(() -> new EntityNotFoundException("Admin not found"));

        Campaign campaign = new Campaign();
        campaign.setTenant(tenant);
        campaign.setName(request.campaignName());
        campaign.setTitle(request.title());
        campaign.setBody(request.body());
        campaign.setScheduledAt(request.scheduledAt());
        campaign.setRequestedBy(requestedBy);
        List<CampaignRecipient> recipients = parseRecipients(file, campaign, tenantId);
        if (recipients.isEmpty()) {
            throw new IllegalArgumentException("CSV file must contain at least one recipient");
        }
        tenantQuotaService.assertWithinLimits(tenant, projectedMessageCount(recipients, request.channels()));
        Campaign savedCampaign = campaignRepository.save(campaign);

        NotificationJob job = new NotificationJob();
        job.setTenant(tenant);
        job.setCampaign(savedCampaign);
        job.setCampaignName(request.campaignName());
        job.setTitle(request.title());
        job.setBody(request.body());
        job.setTransactional(request.transactional());
        job.setScheduledAt(request.scheduledAt());
        job.setAudienceType(AudienceType.CSV_UPLOAD);
        job.setAudienceFilter(null);
        job.setRequestedBy(requestedBy);

        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean readyNow = !request.scheduledAt().isAfter(now);
        job.setStatus(readyNow ? JobStatus.FANOUT_PENDING : JobStatus.QUEUED);
        request.channels().forEach(job::addChannel);

        NotificationJob savedJob = notificationJobRepository.save(job);
        savedCampaign.setNotificationJob(savedJob);
        campaignRecipientRepository.saveAll(recipients);

        if (readyNow) {
            notificationJobService.enqueueJobReady(savedJob, now);
        }

        try (StructuredLogContext ignored = StructuredLogContext.open()
                .put("tenantId", tenantId)
                .put("campaignId", savedCampaign.getId())
                .put("status", savedJob.getStatus())) {
            log.info("Campaign created with {} recipients and notificationJobId={}", recipients.size(), savedJob.getId());
        }

        return new CampaignCreatedResponse(savedCampaign.getId(), recipients.size(), readyNow);
    }

    @Transactional
    public RetryFailuresResponse retryFailures(Long campaignId) {
        Long tenantId = tenantContext.requireTenantId();
        Campaign campaign = campaignRepository.findByIdAndTenant_Id(
                        campaignId,
                        tenantId
                )
                .orElseThrow(() -> new EntityNotFoundException("Campaign not found"));
        NotificationJob notificationJob = campaign.getNotificationJob();
        if (notificationJob == null || notificationJob.getAudienceType() != AudienceType.CSV_UPLOAD) {
            throw new EntityNotFoundException("Campaign not found");
        }

        List<DeliveryTask> failedTasks = deliveryTaskRepository.findByJobIdAndTenantIdAndStatus(
                notificationJob.getId(),
                tenantId,
                DeliveryStatus.FAILED
        );

        failedTasks.forEach(task -> {
            task.setStatus(DeliveryStatus.PENDING);
            task.setRetryCount(0);
            task.setNextRetryAt(null);
            task.setLockedAt(null);
            task.setLastErrorCode(null);
            task.setLastErrorMessage(null);
        });
        deliveryTaskRepository.flush();

        failedTasks.forEach(task -> rabbitTemplate.convertAndSend(
                "",
                queueRoutingService.queueFor(task.getChannel()),
                new DeliveryTaskReadyEvent(task.getId(), notificationJob.getId(), tenantId, task.getChannel())
        ));

        if (!failedTasks.isEmpty()) {
            jobStatusAggregatorService.refreshJobStatus(notificationJob.getId());
        }

        try (StructuredLogContext ignored = StructuredLogContext.open()
                .put("tenantId", tenantId)
                .put("campaignId", campaignId)
                .put("retryCount", failedTasks.size())
                .put("status", failedTasks.isEmpty() ? notificationJob.getStatus() : DeliveryStatus.PENDING)) {
            log.info("Requeued failed campaign notifications count={}", failedTasks.size());
        }

        return new RetryFailuresResponse(campaignId, failedTasks.size());
    }

    private List<CampaignRecipient> parseRecipients(MultipartFile file, Campaign campaign, Long tenantId) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setIgnoreEmptyLines(true)
                     .setTrim(true)
                     .build()
                     .parse(reader)) {

            if (parser.getHeaderMap() == null || !parser.getHeaderMap().containsKey("userId")) {
                throw new IllegalArgumentException("CSV header must contain userId");
            }

            Set<String> seenUserIds = new HashSet<>();
            List<CampaignRecipient> recipients = new ArrayList<>();
            for (CSVRecord record : parser) {
                String userId = readRequired(record, "userId");
                if (!seenUserIds.add(userId)) {
                    throw new IllegalArgumentException("Duplicate userId in CSV: " + userId);
                }

                CampaignRecipient recipient = new CampaignRecipient();
                recipient.setCampaign(campaign);
                recipient.setTenantId(tenantId);
                recipient.setUserId(userId);
                recipient.setDisplayName(readOptional(record, "displayName"));
                recipient.setEmail(readOptional(record, "email"));
                recipient.setMobileNo(readOptional(record, "mobileNo"));
                recipient.setTimeZone(readOptional(record, "timeZone", "UTC"));
                recipient.setPushToken(readOptional(record, "pushToken"));
                recipient.setPushProvider(readOptional(record, "pushProvider", DEFAULT_PUSH_PROVIDER));
                recipient.setEmailOptIn(readBoolean(record, "emailOptIn", true));
                recipient.setSmsOptIn(readBoolean(record, "smsOptIn", true));
                recipient.setPushOptIn(readBoolean(record, "pushOptIn", true));
                recipient.setStatus(readStatus(record, "status", RecipientStatus.ACTIVE));
                recipients.add(recipient);
            }
            return recipients;
        } catch (IOException exception) {
            throw new IllegalArgumentException("Failed to read CSV file", exception);
        }
    }

    private String readRequired(CSVRecord record, String header) {
        String value = readOptional(record, header);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("CSV field is required: " + header + " at row " + record.getRecordNumber());
        }
        return value;
    }

    private String readOptional(CSVRecord record, String header) {
        return readOptional(record, header, null);
    }

    private String readOptional(CSVRecord record, String header, String defaultValue) {
        if (!record.isMapped(header)) {
            return defaultValue;
        }
        String value = record.get(header);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private boolean readBoolean(CSVRecord record, String header, boolean defaultValue) {
        String value = readOptional(record, header);
        return value == null ? defaultValue : Boolean.parseBoolean(value);
    }

    private RecipientStatus readStatus(CSVRecord record, String header, RecipientStatus defaultValue) {
        String value = readOptional(record, header);
        return value == null ? defaultValue : RecipientStatus.valueOf(value.toUpperCase(Locale.ROOT));
    }

    private long projectedMessageCount(List<CampaignRecipient> recipients,
                                       Set<com.notification.pipeline.delivery.Channel> channels) {
        long count = 0;
        for (CampaignRecipient recipient : recipients) {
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
                    && hasText(recipient.getPushToken())) {
                count++;
            }
        }
        return count;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
