package com.notification.pipeline.recipient;

import com.notification.pipeline.delivery.Channel;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipientChannelSuppressionRepository extends JpaRepository<RecipientChannelSuppression, Long> {

    Optional<RecipientChannelSuppression> findByTenantIdAndUserIdAndChannel(Long tenantId, String userId, Channel channel);
}
