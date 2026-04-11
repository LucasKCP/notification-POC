package com.notification.pipeline.job;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface NotificationJobRepository extends JpaRepository<NotificationJob, Long> {

    @EntityGraph(attributePaths = {"channels", "requestedBy"})
    Page<NotificationJob> findByTenant_IdOrderByCreatedAtDesc(Long tenantId, Pageable pageable);

    @EntityGraph(attributePaths = {"channels", "requestedBy"})
    Page<NotificationJob> findByTenant_IdAndAudienceTypeOrderByCreatedAtDesc(Long tenantId,
                                                                             AudienceType audienceType,
                                                                             Pageable pageable);

    @EntityGraph(attributePaths = {"channels", "requestedBy"})
    Optional<NotificationJob> findByIdAndTenant_Id(Long id, Long tenantId);

    @EntityGraph(attributePaths = {"channels", "requestedBy"})
    Optional<NotificationJob> findByIdAndTenant_IdAndAudienceType(Long id, Long tenantId, AudienceType audienceType);

    @Query("""
            select job from NotificationJob job
            where job.status = com.notification.pipeline.job.JobStatus.QUEUED
              and job.scheduledAt <= :now
            order by job.scheduledAt asc
            """)
    List<NotificationJob> findDueJobs(OffsetDateTime now, Pageable pageable);

    long countByTenant_IdAndCreatedAtBetween(Long tenantId, OffsetDateTime start, OffsetDateTime end);
}
