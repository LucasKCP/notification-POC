package com.notification.pipeline.campaign;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CampaignRepository extends JpaRepository<Campaign, Long> {

    @EntityGraph(attributePaths = {"requestedBy", "notificationJob", "notificationJob.channels"})
    Page<Campaign> findByTenant_IdOrderByCreatedAtDesc(Long tenantId, Pageable pageable);

    @EntityGraph(attributePaths = {"requestedBy", "notificationJob", "notificationJob.channels"})
    Optional<Campaign> findByIdAndTenant_Id(Long id, Long tenantId);

    long countByTenant_IdAndCreatedAtBetween(Long tenantId, OffsetDateTime start, OffsetDateTime end);
}
