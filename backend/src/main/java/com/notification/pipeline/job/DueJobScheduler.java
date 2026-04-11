package com.notification.pipeline.job;

import com.notification.pipeline.config.AppProperties;
import java.time.Clock;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class DueJobScheduler {

    private final NotificationJobRepository notificationJobRepository;
    private final NotificationJobService notificationJobService;
    private final AppProperties appProperties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.due-job-delay-ms:15000}")
    @Transactional
    public void enqueueDueJobs() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        notificationJobRepository.findDueJobs(now, PageRequest.of(0, appProperties.getWorkers().getDueJobBatchSize()))
                .forEach(job -> {
                    job.setStatus(JobStatus.FANOUT_PENDING);
                    notificationJobService.enqueueJobReady(job, now);
                });
    }
}
