package com.notification.pipeline.auth;

import java.util.List;

public record MeResponse(
        Long adminUserId,
        String username,
        List<TenantOptionResponse> tenants
) {
}
