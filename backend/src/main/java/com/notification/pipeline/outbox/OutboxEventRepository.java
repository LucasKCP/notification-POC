package com.notification.pipeline.outbox;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    @Query("""
            select event from OutboxEvent event
            where event.status = com.notification.pipeline.outbox.OutboxStatus.NEW
              and event.availableAt <= :now
            order by event.createdAt asc
            """)
    List<OutboxEvent> findReadyToPublish(OffsetDateTime now, Pageable pageable);
}
