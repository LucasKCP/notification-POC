package com.notification.pipeline.job;

import com.notification.pipeline.delivery.Channel;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "notification_job_channel")
public class NotificationJobChannel {

    @EmbeddedId
    private NotificationJobChannelId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("jobId")
    @JoinColumn(name = "job_id", nullable = false)
    private NotificationJob job;

    @Enumerated(EnumType.STRING)
    @jakarta.persistence.Column(name = "channel", nullable = false, length = 16, insertable = false, updatable = false)
    private Channel channel;
}
