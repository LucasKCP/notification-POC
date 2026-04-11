package com.notification.pipeline.tenant;

import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.job.NotificationJobRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TenantQuotaServiceTest {

    @Test
    void rejectsWhenMonthlyMessageLimitWouldBeExceeded() {
        NotificationJobRepository jobRepository = mock(NotificationJobRepository.class);
        DeliveryTaskRepository taskRepository = mock(DeliveryTaskRepository.class);
        when(jobRepository.countByTenant_IdAndCreatedAtBetween(any(), any(), any())).thenReturn(1L);
        when(taskRepository.countByTenantIdAndCreatedAtBetween(any(), any(), any())).thenReturn(9L);

        Tenant tenant = new Tenant();
        tenant.setId(1L);
        tenant.setMonthlyCampaignLimit(10);
        tenant.setMonthlyMessageLimit(10);

        TenantQuotaService service = new TenantQuotaService(
                jobRepository,
                taskRepository,
                Clock.fixed(Instant.parse("2026-04-09T00:00:00Z"), ZoneOffset.UTC)
        );

        assertThatThrownBy(() -> service.assertWithinLimits(tenant, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("monthly message limit");
    }
}
