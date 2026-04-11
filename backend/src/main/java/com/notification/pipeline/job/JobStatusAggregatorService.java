package com.notification.pipeline.job;

import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.reporting.JobCounters;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class JobStatusAggregatorService {

    private final NotificationJobRepository notificationJobRepository;
    private final DeliveryTaskRepository deliveryTaskRepository;

    @Transactional
    public void refreshJobStatus(Long jobId) {
        NotificationJob job = notificationJobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found"));
        Map<Long, JobCounters> countersByJob = deliveryTaskRepository.summarizeByJobIds(java.util.List.of(jobId))
                .stream()
                .collect(java.util.stream.Collectors.toMap(JobCounters::jobId, java.util.function.Function.identity()));
        JobCounters counters = countersByJob.get(jobId);

        if (counters == null || counters.totalCount() == 0) {
            job.setStatus(JobStatus.COMPLETED);
            return;
        }

        long terminal = counters.sentCount() + counters.failedCount() + counters.skippedCount() + counters.discardedCount();
        if (terminal < counters.totalCount()) {
            job.setStatus(JobStatus.DELIVERING);
            return;
        }

        if (counters.failedCount() == 0) {
            job.setStatus(JobStatus.COMPLETED);
        } else if (counters.sentCount() == 0 && counters.skippedCount() == 0 && counters.discardedCount() == 0) {
            job.setStatus(JobStatus.FAILED);
        } else {
            job.setStatus(JobStatus.PARTIALLY_FAILED);
        }
    }
}
