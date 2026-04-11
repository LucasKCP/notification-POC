package com.notification.pipeline.campaign;

import com.notification.pipeline.auth.AuthenticatedAdmin;
import com.notification.pipeline.common.TenantContext;
import com.notification.pipeline.delivery.Channel;
import com.notification.pipeline.delivery.DeliveryAttemptRepository;
import com.notification.pipeline.delivery.DeliveryStatus;
import com.notification.pipeline.delivery.DeliveryTask;
import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.job.JobStatus;
import com.notification.pipeline.job.NotificationJob;
import com.notification.pipeline.job.NotificationJobRepository;
import com.notification.pipeline.outbox.JobReadyEvent;
import com.notification.pipeline.provider.ProviderDispatchLogRepository;
import com.notification.pipeline.worker.DeliveryTaskReadyEvent;
import com.notification.pipeline.worker.DeliveryWorkerService;
import com.notification.pipeline.worker.FanOutConsumer;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mock.web.MockMultipartFile;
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
class CampaignWorkflowIntegrationTest {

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
        registry.add("app.provider.latency-min-ms", () -> 0);
        registry.add("app.provider.latency-max-ms", () -> 0);
        registry.add("app.provider.failure-rate", () -> 0.0d);
    }

    @Autowired
    private DataSource dataSource;

    @Autowired
    private CampaignService campaignService;

    @Autowired
    private CampaignRecipientRepository campaignRecipientRepository;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private NotificationJobRepository notificationJobRepository;

    @Autowired
    private DeliveryTaskRepository deliveryTaskRepository;

    @Autowired
    private DeliveryAttemptRepository deliveryAttemptRepository;

    @Autowired
    private ProviderDispatchLogRepository providerDispatchLogRepository;

    @Autowired
    private DeliveryWorkerService deliveryWorkerService;

    @Autowired
    private FanOutConsumer fanOutConsumer;

    @Autowired
    private TenantContext tenantContext;

    @MockBean
    private RabbitTemplate rabbitTemplate;

    @BeforeAll
    void loadSchema() {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
                new org.springframework.core.io.FileSystemResource("../ddl/001_init.sql"),
                new org.springframework.core.io.FileSystemResource("../ddl/002_seed_dev.sql")
        );
        populator.execute(dataSource);
    }

    @Test
    void createsCampaignFromCsvAndFansOutOnlyUploadedRecipients() {
        tenantContext.setTenantId(1L);
        CampaignCreatedResponse response = campaignService.createCampaign(
                new CreateCampaignRequest(
                        "CSV Campaign",
                        "Payment Reminder",
                        "Please review your account activity.",
                        true,
                        OffsetDateTime.now().plusMinutes(1),
                        Set.of(Channel.EMAIL, Channel.SMS, Channel.PUSH)
                ),
                new MockMultipartFile(
                        "file",
                        "recipients.csv",
                        "text/csv",
                        """
                        userId,displayName,email,mobileNo,pushToken,pushProvider
                        csv-001,Alice CSV,alice.csv@example.com,+60150000001,push-csv-001,FCM
                        csv-002,Bob CSV,bob.csv@example.com,+60150000002,,
                        csv-003,Push Only,,,push-csv-003,APNS
                        """.getBytes()
                ),
                new AuthenticatedAdmin(1L, "admin", Set.of(1L, 2L))
        );
        tenantContext.clear();

        assertThat(campaignRecipientRepository.countByCampaign_IdAndTenantId(response.id(), 1L)).isEqualTo(3);

        Campaign campaign = campaignRepository.findById(response.id()).orElseThrow();
        NotificationJob notificationJob = campaign.getNotificationJob();
        notificationJob.setScheduledAt(OffsetDateTime.now().minusSeconds(1));
        notificationJob.setStatus(JobStatus.FANOUT_PENDING);

        fanOutConsumer.onJobReady(new JobReadyEvent(notificationJob.getId(), 1L));

        var tasks = deliveryTaskRepository.findAll().stream()
                .filter(task -> task.getJob().getId().equals(notificationJob.getId()))
                .sorted(Comparator.comparing(DeliveryTask::getId))
                .toList();

        assertThat(tasks).hasSize(6);
        assertThat(tasks).extracting(DeliveryTask::getUserId)
                .containsExactly("csv-001", "csv-001", "csv-001", "csv-002", "csv-002", "csv-003");
        assertThat(tasks).extracting(DeliveryTask::getDestination)
                .doesNotContain("alice@example.com", "retry@example.com", "invalid@example.com");

        tasks.forEach(task -> deliveryWorkerService.process(
                new DeliveryTaskReadyEvent(task.getId(), notificationJob.getId(), 1L, task.getChannel()),
                task.getChannel()
        ));

        var refreshedTasks = deliveryTaskRepository.findAll().stream()
                .filter(task -> task.getJob().getId().equals(notificationJob.getId()))
                .toList();

        assertThat(deliveryAttemptRepository.count()).isEqualTo(6);
        assertThat(providerDispatchLogRepository.count()).isEqualTo(6);
        assertThat(deliveryAttemptRepository.findAll()).allMatch(attempt -> attempt.getTenantId().equals(1L));
        assertThat(refreshedTasks).extracting(DeliveryTask::getStatus).containsOnly(DeliveryStatus.SENT);
    }
}
