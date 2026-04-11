package com.notification.pipeline.auth;

import java.util.List;

public record LoginResponse(
        String token,
        Long adminUserId,
        String username,
        List<TenantOptionResponse> tenants
) {
}
