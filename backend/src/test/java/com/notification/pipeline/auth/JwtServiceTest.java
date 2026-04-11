package com.notification.pipeline.auth;

import com.notification.pipeline.config.AppProperties;
import com.notification.pipeline.tenant.Tenant;
import com.notification.pipeline.tenant.TenantStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    @Test
    void issuesAndParsesJwtForAllowedTenants() {
        AppProperties properties = new AppProperties();
        properties.getJwt().setIssuer("test-issuer");
        properties.getJwt().setSecret("change-me-change-me-change-me-change-me");
        properties.getJwt().setExpirationMinutes(120);

        Tenant tenant = new Tenant();
        tenant.setId(9L);
        tenant.setCode("bank-app");
        tenant.setName("Bank App");
        tenant.setStatus(TenantStatus.ACTIVE);

        AdminUser adminUser = new AdminUser();
        adminUser.setId(5L);
        adminUser.setUsername("admin");
        adminUser.setPasswordHash("ignored");
        adminUser.setStatus(AdminUserStatus.ACTIVE);
        adminUser.setAllowedTenants(Set.of(tenant));

        JwtService jwtService = new JwtService(properties);
        String token = jwtService.issueToken(adminUser);

        AuthenticatedAdmin authenticatedAdmin = jwtService.parse(token);

        assertThat(authenticatedAdmin.adminUserId()).isEqualTo(5L);
        assertThat(authenticatedAdmin.username()).isEqualTo("admin");
        assertThat(authenticatedAdmin.tenantIds()).containsExactly(9L);
    }
}
