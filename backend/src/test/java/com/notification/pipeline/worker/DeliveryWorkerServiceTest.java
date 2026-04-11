package com.notification.pipeline.worker;

import com.notification.pipeline.config.AppProperties;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryAttemptRepository;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.job.JobStatusAggregatorService;
import com.notification.pipeline.job.NotificationJob;
import com.notification.pipeline.sender.ChannelSender;
import com.notification.pipeline.sender.SendResult;
import com.notification.pipeline.sender.SenderRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeliveryWorkerServiceTest {

    private DeliveryTaskRepository deliveryTaskRepository;
    private DeliveryAttemptRepository deliveryAttemptRepository;
    private JobStatusAggregatorService jobStatusAggregatorService;
    private SenderRegistry senderRegistry;
    private Clock clock;
    private DeliveryWorkerService deliveryWorkerService;

    @BeforeEach
    void setUp() {
        deliveryTaskRepository = mock(DeliveryTaskRepository.class);
        deliveryAttemptRepository = mock(DeliveryAttemptRepository.class);
        jobStatusAggregatorService = mock(JobStatusAggregatorService.class);
        ChannelSender sender = mock(ChannelSender.class);
        when(sender.channel()).thenReturn(Channel.EMAIL);
        senderRegistry = new SenderRegistry(List.of(sender));

        AppProperties properties = new AppProperties();
        properties.getWorkers().setRetryBackoffMinutes(List.of(1, 5, 15));
        clock = Clock.fixed(Instant.parse("2026-04-08T00:00:00Z"), ZoneOffset.UTC);

        deliveryWorkerService = new DeliveryWorkerService(
                deliveryTaskRepository,
                deliveryAttemptRepository,
                senderRegistry,
                properties,
                jobStatusAggregatorService,
                clock
        );
    }

    @Test
    void marksTaskForRetryWithConfiguredBackoff() {
        DeliveryTask task = baseTask();
        task.setRetryCount(0);
        task.setMaxRetryCount(3);

        ChannelSender sender = senderRegistry.get(Channel.EMAIL);
        when(sender.send(task)).thenReturn(new SendResult(false, true, null, "TEMP", "retry later", null));
        when(deliveryTaskRepository.findByIdForUpdate(44L)).thenReturn(Optional.of(task));

        deliveryWorkerService.process(new DeliveryTaskReadyEvent(44L, 99L, 1L, Channel.EMAIL), Channel.EMAIL);

        assertThat(task.getStatus()).isEqualTo(DeliveryStatus.RETRY);
        assertThat(task.getRetryCount()).isEqualTo(1);
        assertThat(task.getNextRetryAt()).isEqualTo(OffsetDateTime.parse("2026-04-08T00:01:00Z"));
        verify(jobStatusAggregatorService).refreshJobStatus(99L);
    }

    @Test
    void marksTaskFailedAfterRetryBudgetIsExhausted() {
        DeliveryTask task = baseTask();
        task.setRetryCount(3);
        task.setMaxRetryCount(3);

        ChannelSender sender = senderRegistry.get(Channel.EMAIL);
        when(sender.send(task)).thenReturn(new SendResult(false, true, null, "TEMP", "retry later", null));
        when(deliveryTaskRepository.findByIdForUpdate(44L)).thenReturn(Optional.of(task));

        deliveryWorkerService.process(new DeliveryTaskReadyEvent(44L, 99L, 1L, Channel.EMAIL), Channel.EMAIL);

        assertThat(task.getStatus()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(task.getNextRetryAt()).isNull();
    }

    private DeliveryTask baseTask() {
        NotificationJob job = new NotificationJob();
        job.setId(99L);

        DeliveryTask task = new DeliveryTask();
        task.setId(44L);
        task.setJob(job);
        task.setChannel(Channel.EMAIL);
        task.setDestination("retry@example.com");
        task.setStatus(DeliveryStatus.PENDING);
        return task;
    }
}
