package com.notification.pipeline.job;

import com.notification.pipeline.campaign.Campaign;
import com.fasterxml.jackson.databind.JsonNode;
import com.notification.pipeline.auth.AdminUser;
import com.notification.pipeline.common.AuditableEntity;
import com.notification.pipeline.tenant.Tenant;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "notification_job")
public class NotificationJob extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id", unique = true)
    private Campaign campaign;

    @Column(name = "campaign_name", length = 255)
    private String campaignName;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "transactional", nullable = false)
    private boolean transactional;

    @Column(name = "scheduled_at", nullable = false)
    private OffsetDateTime scheduledAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "audience_type", nullable = false, length = 32)
    private AudienceType audienceType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "audience_filter", columnDefinition = "jsonb")
    private JsonNode audienceFilter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_admin_id", nullable = false)
    private AdminUser requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private JobStatus status;

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<NotificationJobChannel> channels = new LinkedHashSet<>();

    public void addChannel(com.notification.pipeline.delivery.Channel channel) {
        NotificationJobChannel jobChannel = new NotificationJobChannel();
        jobChannel.setId(new NotificationJobChannelId(null, channel));
        jobChannel.setJob(this);
        jobChannel.setChannel(channel);
        channels.add(jobChannel);
    }
}
