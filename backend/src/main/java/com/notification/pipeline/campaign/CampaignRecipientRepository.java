package com.notification.pipeline.campaign;

import com.notification.pipeline.recipient.RecipientStatus;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CampaignRecipientRepository extends JpaRepository<CampaignRecipient, Long> {

    Page<CampaignRecipient> findByCampaign_IdAndTenantIdAndStatus(Long campaignId,
                                                                  Long tenantId,
                                                                  RecipientStatus status,
                                                                  Pageable pageable);

    List<CampaignRecipient> findByCampaign_IdAndTenantIdAndStatus(Long campaignId, Long tenantId, RecipientStatus status);

    long countByCampaign_IdAndTenantId(Long campaignId, Long tenantId);
}
