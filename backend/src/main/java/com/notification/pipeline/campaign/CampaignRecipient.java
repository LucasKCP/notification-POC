package com.notification.pipeline.campaign;

import com.notification.pipeline.common.AuditableEntity;
import com.notification.pipeline.recipient.RecipientStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "campaign_recipient")
public class CampaignRecipient extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Column(name = "display_name", length = 255)
    private String displayName;

    @Column(length = 255)
    private String email;

    @Column(name = "mobile_no", length = 32)
    private String mobileNo;

    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone;

    @Column(name = "push_token", length = 512)
    private String pushToken;

    @Column(name = "push_provider", length = 32)
    private String pushProvider;

    @Column(name = "email_opt_in", nullable = false)
    private boolean emailOptIn;

    @Column(name = "sms_opt_in", nullable = false)
    private boolean smsOptIn;

    @Column(name = "push_opt_in", nullable = false)
    private boolean pushOptIn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private RecipientStatus status;
}
