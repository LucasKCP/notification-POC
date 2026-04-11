package com.notification.pipeline.delivery;

import com.notification.pipeline.reporting.ChannelCounters;
import com.notification.pipeline.reporting.JobCounters;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;

public interface DeliveryTaskRepository extends JpaRepository<DeliveryTask, Long>, JpaSpecificationExecutor<DeliveryTask> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select task from DeliveryTask task join fetch task.job where task.id = :id")
    Optional<DeliveryTask> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select new com.notification.pipeline.reporting.JobCounters(
                task.job.id,
                count(task),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.PENDING then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.PROCESSING then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.SENT then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.FAILED then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.RETRY then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.SKIPPED then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.DELAYED then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.DISCARDED then 1 else 0 end)
            )
            from DeliveryTask task
            where task.job.id in :jobIds
            group by task.job.id
            """)
    List<JobCounters> summarizeByJobIds(@Param("jobIds") Collection<Long> jobIds);

    @Query("""
            select new com.notification.pipeline.reporting.ChannelCounters(
                task.channel,
                count(task),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.SENT then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.FAILED then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.RETRY then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.SKIPPED then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.DELAYED then 1 else 0 end),
                sum(case when task.status = com.notification.pipeline.delivery.DeliveryStatus.DISCARDED then 1 else 0 end)
            )
            from DeliveryTask task
            where task.job.id = :jobId
            group by task.channel
            """)
    List<ChannelCounters> summarizeByChannel(@Param("jobId") Long jobId);

    Page<DeliveryTask> findByJobIdAndTenantId(Long jobId, Long tenantId, Pageable pageable);

    List<DeliveryTask> findByJobIdAndTenantIdAndStatus(Long jobId, Long tenantId, DeliveryStatus status);

    @Query("""
            select task.idempotencyKey
            from DeliveryTask task
            where task.job.id = :jobId
              and task.idempotencyKey in :keys
            """)
    java.util.Set<String> findExistingIdempotencyKeys(@Param("jobId") Long jobId,
                                                      @Param("keys") Collection<String> keys);

    List<DeliveryTask> findTop100ByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
            DeliveryStatus status,
            OffsetDateTime nextRetryAt
    );

    List<DeliveryTask> findTop100ByStatusInAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
            Collection<DeliveryStatus> statuses,
            OffsetDateTime nextRetryAt
    );

    long countByTenantIdAndCreatedAtBetween(Long tenantId, OffsetDateTime start, OffsetDateTime end);

    boolean existsByTenantIdAndDeduplicationKeyAndStatusAndUpdatedAtGreaterThanEqual(
            Long tenantId,
            String deduplicationKey,
            DeliveryStatus status,
            OffsetDateTime updatedAt
    );
}
