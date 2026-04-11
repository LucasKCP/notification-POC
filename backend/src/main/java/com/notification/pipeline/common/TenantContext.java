package com.notification.pipeline.common;

import org.springframework.stereotype.Component;

@Component
public class TenantContext {

    private static final ThreadLocal<Long> CURRENT_TENANT = new ThreadLocal<>();

    public void setTenantId(Long tenantId) {
        CURRENT_TENANT.set(tenantId);
    }

    public Long getTenantId() {
        return CURRENT_TENANT.get();
    }

    public Long requireTenantId() {
        Long tenantId = CURRENT_TENANT.get();
        if (tenantId == null) {
            throw new IllegalArgumentException("X-Tenant-Id header is required");
        }
        return tenantId;
    }

    public void clear() {
        CURRENT_TENANT.remove();
    }
}
