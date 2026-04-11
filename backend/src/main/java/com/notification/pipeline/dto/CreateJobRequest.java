package com.notification.pipeline.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.notification.pipeline.delivery.Channel;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.Set;

public record CreateJobRequest(
        @NotBlank String campaignName,
        @NotBlank String title,
        @NotBlank String body,
        boolean transactional,
        @NotNull @FutureOrPresent OffsetDateTime scheduledAt,
        @NotEmpty Set<Channel> channels,
        JsonNode audienceFilter
) {
}
