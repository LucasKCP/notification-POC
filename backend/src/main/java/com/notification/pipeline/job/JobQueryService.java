package com.notification.pipeline.job;

import com.notification.pipeline.common.TenantContext;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.dto.ChannelSummaryResponse;
import com.notification.pipeline.dto.DeliveryTaskResponse;
import com.notification.pipeline.dto.JobDetailResponse;
import com.notification.pipeline.dto.JobSummaryResponse;
import com.notification.pipeline.dto.PagedResponse;
import com.notification.pipeline.reporting.JobCounters;
import jakarta.persistence.EntityNotFoundException;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class JobQueryService {

    private final NotificationJobRepository notificationJobRepository;
    private final DeliveryTaskRepository deliveryTaskRepository;
    private final TenantContext tenantContext;

    public PagedResponse<JobSummaryResponse> listJobs(int page, int size) {
        Long tenantId = tenantContext.requireTenantId();
        Page<NotificationJob> jobs = notificationJobRepository.findByTenant_IdOrderByCreatedAtDesc(
                tenantId,
                PageRequest.of(page, size)
        );

        Map<Long, JobCounters> countersByJobId = countersByJobId(jobs.stream().map(NotificationJob::getId).toList());
        Page<JobSummaryResponse> content = jobs.map(job -> {
            JobCounters counters = countersByJobId.getOrDefault(job.getId(), zeroCounters(job.getId()));
            return new JobSummaryResponse(
                    job.getId(),
                    job.getCampaignName(),
                    job.getTitle(),
                    job.getStatus(),
                    job.getScheduledAt(),
                    job.getCreatedAt(),
                    job.getChannels().stream().map(NotificationJobChannel::getChannel).collect(Collectors.toSet()),
                    counters.totalCount(),
                    counters.sentCount(),
                    counters.failedCount(),
                    counters.retryCount()
            );
        });
        return PagedResponse.from(content);
    }

    public JobDetailResponse getJob(Long jobId) {
        Long tenantId = tenantContext.requireTenantId();
        NotificationJob job = notificationJobRepository.findByIdAndTenant_Id(jobId, tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Job not found"));

        JobCounters counters = countersByJobId(Collections.singleton(jobId))
                .getOrDefault(jobId, zeroCounters(jobId));

        return new JobDetailResponse(
                job.getId(),
                job.getCampaignName(),
                job.getTitle(),
                job.getBody(),
                job.getAudienceType(),
                job.getStatus(),
                job.getScheduledAt(),
                job.getCreatedAt(),
                job.getUpdatedAt(),
                job.getRequestedBy().getUsername(),
                job.getChannels().stream().map(NotificationJobChannel::getChannel).collect(Collectors.toSet()),
                counters.totalCount(),
                counters.pendingCount(),
                counters.processingCount(),
                counters.sentCount(),
                counters.failedCount(),
                counters.retryCount(),
                deliveryTaskRepository.summarizeByChannel(jobId).stream()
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

    public PagedResponse<DeliveryTaskResponse> listTasks(Long jobId,
                                                         Optional<Channel> channel,
                                                         Optional<DeliveryStatus> status,
                                                         int page,
                                                         int size) {
        Long tenantId = tenantContext.requireTenantId();
        Specification<DeliveryTask> specification = Specification.<DeliveryTask>where((root, query, cb) ->
                cb.equal(root.get("job").get("id"), jobId))
                .and((root, query, cb) -> cb.equal(root.get("tenantId"), tenantId));

        if (channel.isPresent()) {
            specification = specification.and((root, query, cb) -> cb.equal(root.get("channel"), channel.get()));
        }

        if (status.isPresent()) {
            specification = specification.and((root, query, cb) -> cb.equal(root.get("status"), status.get()));
        }

        Page<DeliveryTaskResponse> content = deliveryTaskRepository.findAll(specification, PageRequest.of(page, size))
                .map(task -> new DeliveryTaskResponse(
                        task.getId(),
                        task.getUserId(),
                        task.getChannel(),
                        task.getProvider(),
                        task.getDestination(),
                        task.getStatus(),
                        task.getRetryCount(),
                        task.getLastErrorCode(),
                        task.getLastErrorMessage(),
                        task.getNextRetryAt(),
                        task.getUpdatedAt()
                ));

        return PagedResponse.from(content);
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
