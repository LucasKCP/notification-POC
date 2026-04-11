package com.notification.pipeline.auth;

import java.util.Set;

public record AuthenticatedAdmin(
        Long adminUserId,
        String username,
        Set<Long> tenantIds
) {
}
