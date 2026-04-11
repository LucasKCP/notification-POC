package com.notification.pipeline.job;

import com.notification.pipeline.auth.AuthenticatedAdmin;
import com.notification.pipeline.common.TenantContext;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryAttemptRepository;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.dto.CreateJobRequest;
import com.notification.pipeline.outbox.JobReadyEvent;
import com.notification.pipeline.recipient.RecipientContactRepository;
import com.notification.pipeline.worker.DeliveryTaskReadyEvent;
import com.notification.pipeline.worker.DeliveryWorkerService;
import com.notification.pipeline.worker.FanOutConsumer;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NotificationPipelineIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Container
    static RabbitMQContainer rabbitmq = new RabbitMQContainer("rabbitmq:3.13-management");

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.rabbitmq.host", rabbitmq::getHost);
        registry.add("spring.rabbitmq.port", rabbitmq::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbitmq::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbitmq::getAdminPassword);
    }

    @Autowired
    private DataSource dataSource;

    @Autowired
    private NotificationJobService notificationJobService;

    @Autowired
    private FanOutConsumer fanOutConsumer;

    @Autowired
    private DeliveryWorkerService deliveryWorkerService;

    @Autowired
    private DeliveryTaskRepository deliveryTaskRepository;

    @Autowired
    private DeliveryAttemptRepository deliveryAttemptRepository;

    @Autowired
    private NotificationJobRepository notificationJobRepository;

    @Autowired
    private RecipientContactRepository recipientContactRepository;

    @Autowired
    private TenantContext tenantContext;

    @BeforeAll
    void loadSchema() {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                new FileSystemResource("../ddl/001_init.sql"),
                new FileSystemResource("../ddl/002_seed_dev.sql")
        );
        populator.execute(dataSource);
    }

    @Test
    void createsFansOutAndProcessesAJobAcrossChannels() {
        assertThat(recipientContactRepository.count()).isGreaterThan(0);

        tenantContext.setTenantId(1L);
        Long jobId = notificationJobService.createJob(
                new CreateJobRequest(
                        "Daily reminder",
                        "Daily Reminder",
                        "Please review your account activity.",
                        true,
                        OffsetDateTime.now().plusMinutes(1),
                        Set.of(Channel.PUSH, Channel.EMAIL, Channel.SMS),
                        null
                ),
                new AuthenticatedAdmin(1L, "admin", Set.of(1L, 2L))
        );
        tenantContext.clear();

        NotificationJob job = notificationJobRepository.findById(jobId).orElseThrow();
        job.setScheduledAt(OffsetDateTime.now().minusSeconds(1));
        job.setStatus(JobStatus.FANOUT_PENDING);

        fanOutConsumer.onJobReady(new JobReadyEvent(jobId, 1L));

        List<DeliveryTask> tasks = deliveryTaskRepository.findAll()
                .stream()
                .filter(task -> task.getJob().getId().equals(jobId))
                .sorted(Comparator.comparing(DeliveryTask::getId))
                .toList();

        assertThat(tasks).hasSize(9);
        assertThat(tasks).allMatch(task -> task.getIdempotencyKey().startsWith(jobId + ":"));

        tasks.forEach(task -> deliveryWorkerService.process(
                new DeliveryTaskReadyEvent(task.getId(), jobId, 1L, task.getChannel()),
                task.getChannel()
        ));

        NotificationJob refreshedJob = notificationJobRepository.findById(jobId).orElseThrow();
        assertThat(deliveryAttemptRepository.count()).isEqualTo(9);
        assertThat(tasks).extracting(DeliveryTask::getStatus)
                .contains(DeliveryStatus.SENT, DeliveryStatus.FAILED, DeliveryStatus.RETRY);
        assertThat(refreshedJob.getStatus()).isIn(JobStatus.DELIVERING, JobStatus.PARTIALLY_FAILED);
    }

    @Test
    void skipsDuplicateFanOutTasksForTheSameJob() {
        tenantContext.setTenantId(1L);
        Long jobId = notificationJobService.createJob(
                new CreateJobRequest(
                        "Duplicate fanout check",
                        "Reminder",
                        "Please review your account activity.",
                        true,
                        OffsetDateTime.now().plusMinutes(1),
                        Set.of(Channel.PUSH, Channel.EMAIL, Channel.SMS),
                        null
                ),
                new AuthenticatedAdmin(1L, "admin", Set.of(1L, 2L))
        );
        tenantContext.clear();

        NotificationJob job = notificationJobRepository.findById(jobId).orElseThrow();
        job.setScheduledAt(OffsetDateTime.now().minusSeconds(1));
        job.setStatus(JobStatus.FANOUT_PENDING);

        fanOutConsumer.onJobReady(new JobReadyEvent(jobId, 1L));
        long firstCount = deliveryTaskRepository.findAll().stream()
                .filter(task -> task.getJob().getId().equals(jobId))
                .count();

        job.setStatus(JobStatus.FANOUT_IN_PROGRESS);
        fanOutConsumer.onJobReady(new JobReadyEvent(jobId, 1L));
        long secondCount = deliveryTaskRepository.findAll().stream()
                .filter(task -> task.getJob().getId().equals(jobId))
                .count();

        assertThat(firstCount).isEqualTo(9);
        assertThat(secondCount).isEqualTo(firstCount);
    }
}
