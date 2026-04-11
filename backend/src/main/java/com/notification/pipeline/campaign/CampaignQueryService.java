package com.notification.pipeline.campaign;

import com.notification.pipeline.common.TenantContext;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.dto.ChannelSummaryResponse;
import com.notification.pipeline.dto.JobDetailResponse;
import com.notification.pipeline.dto.JobSummaryResponse;
import com.notification.pipeline.dto.PagedResponse;
import com.notification.pipeline.job.NotificationJob;
import com.notification.pipeline.job.NotificationJobChannel;
import com.notification.pipeline.reporting.JobCounters;
import jakarta.persistence.EntityNotFoundException;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CampaignQueryService {

    private final CampaignRepository campaignRepository;
    private final DeliveryTaskRepository deliveryTaskRepository;
    private final TenantContext tenantContext;

    public PagedResponse<JobSummaryResponse> listCampaigns(int page, int size) {
        Long tenantId = tenantContext.requireTenantId();
        Page<Campaign> campaigns = campaignRepository.findByTenant_IdOrderByCreatedAtDesc(
                tenantId,
                PageRequest.of(page, size)
        );

        Map<Long, JobCounters> countersByJobId = countersByJobId(campaigns.stream()
                .map(Campaign::getNotificationJob)
                .filter(java.util.Objects::nonNull)
                .map(NotificationJob::getId)
                .toList());
        Page<JobSummaryResponse> content = campaigns.map(campaign -> {
            NotificationJob job = campaign.getNotificationJob();
            JobCounters counters = job == null ? zeroCounters(null) : countersByJobId.getOrDefault(job.getId(), zeroCounters(job.getId()));
            return new JobSummaryResponse(
                    campaign.getId(),
                    campaign.getName(),
                    campaign.getTitle(),
                    job == null ? null : job.getStatus(),
                    campaign.getScheduledAt(),
                    campaign.getCreatedAt(),
                    job == null ? java.util.Set.of() : job.getChannels().stream().map(NotificationJobChannel::getChannel).collect(Collectors.toSet()),
                    counters.totalCount(),
                    counters.sentCount(),
                    counters.failedCount(),
                    counters.retryCount()
            );
        });
        return PagedResponse.from(content);
    }

    public JobDetailResponse getCampaign(Long campaignId) {
        Long tenantId = tenantContext.requireTenantId();
        Campaign campaign = campaignRepository.findByIdAndTenant_Id(
                        campaignId,
                        tenantId
                )
                .orElseThrow(() -> new EntityNotFoundException("Campaign not found"));
        NotificationJob job = campaign.getNotificationJob();
        if (job == null) {
            throw new EntityNotFoundException("Campaign not found");
        }

        JobCounters counters = countersByJobId(Collections.singleton(job.getId()))
                .getOrDefault(job.getId(), zeroCounters(job.getId()));

        return new JobDetailResponse(
                campaign.getId(),
                campaign.getName(),
                campaign.getTitle(),
                campaign.getBody(),
                job.getAudienceType(),
                job.getStatus(),
                campaign.getScheduledAt(),
                campaign.getCreatedAt(),
                campaign.getUpdatedAt(),
                campaign.getRequestedBy().getUsername(),
                job.getChannels().stream().map(NotificationJobChannel::getChannel).collect(Collectors.toSet()),
                counters.totalCount(),
                counters.pendingCount(),
                counters.processingCount(),
                counters.sentCount(),
                counters.failedCount(),
                counters.retryCount(),
                deliveryTaskRepository.summarizeByChannel(job.getId()).stream()
                        .map(summary -> new ChannelSummaryResponse(
                                summary.channel(),
                                summary.totalCount(),
                                summary.sentCount(),
                                summary.failedCount(),
                                summary.retryCount()
                        ))
                        .toList()
        );
    }

    private Map<Long, JobCounters> countersByJobId(Collection<Long> jobIds) {
        if (jobIds.isEmpty()) {
            return Map.of();
        }
        return deliveryTaskRepository.summarizeByJobIds(jobIds)
                .stream()
                .collect(Collectors.toMap(JobCounters::jobId, Function.identity()));
    }

    private JobCounters zeroCounters(Long jobId) {
        return new JobCounters(jobId, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }
}
