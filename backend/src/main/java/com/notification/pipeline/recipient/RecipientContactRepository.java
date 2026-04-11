package com.notification.pipeline.recipient;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipientContactRepository extends JpaRepository<RecipientContact, Long> {

    Page<RecipientContact> findByTenant_IdAndStatus(Long tenantId, RecipientStatus status, Pageable pageable);

    List<RecipientContact> findByTenant_IdAndStatus(Long tenantId, RecipientStatus status);
}
