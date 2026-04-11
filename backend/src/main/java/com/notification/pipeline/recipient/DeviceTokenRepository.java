package com.notification.pipeline.recipient;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

    List<DeviceToken> findByTenant_IdAndUserIdInAndStatus(Long tenantId, Collection<String> userIds, DeviceTokenStatus status);

    List<DeviceToken> findByTenant_IdAndStatus(Long tenantId, DeviceTokenStatus status);
}
