package com.notification.pipeline.tenant;

import com.notification.pipeline.delivery.DeliveryTaskRepository;
import com.notification.pipeline.job.NotificationJobRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TenantQuotaService {

    private final NotificationJobRepository notificationJobRepository;
    private final DeliveryTaskRepository deliveryTaskRepository;
    private final Clock clock;

    public void assertWithinLimits(Tenant tenant, long projectedMessages) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime monthStart = now.withDayOfMonth(1).toLocalDate().atStartOfDay().atOffset(now.getOffset());
        OffsetDateTime nextMonthStart = monthStart.plusMonths(1);

        long currentCampaigns = notificationJobRepository.countByTenant_IdAndCreatedAtBetween(
                tenant.getId(),
                monthStart,
                nextMonthStart
        );
        if (currentCampaigns + 1 > tenant.getMonthlyCampaignLimit()) {
            throw new IllegalArgumentException("Tenant has exceeded monthly campaign limit");
        }

        long currentMessages = deliveryTaskRepository.countByTenantIdAndCreatedAtBetween(
                tenant.getId(),
                monthStart,
                nextMonthStart
        );
        if (currentMessages + projectedMessages > tenant.getMonthlyMessageLimit()) {
            throw new IllegalArgumentException("Tenant has exceeded monthly message limit");
        }
    }
}
