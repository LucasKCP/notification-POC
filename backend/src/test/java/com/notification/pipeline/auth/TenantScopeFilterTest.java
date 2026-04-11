package com.notification.pipeline.auth;

import com.notification.pipeline.common.TenantContext;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

class TenantScopeFilterTest {

    private final TenantContext tenantContext = new TenantContext();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        tenantContext.clear();
    }

    @Test
    void enforcesTenantHeaderAndExposesTenantDuringRequest() throws Exception {
        TenantScopeFilter filter = new TenantScopeFilter(tenantContext);
        AuthenticatedAdmin principal = new AuthenticatedAdmin(1L, "admin", Set.of(1L, 2L));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "token")
        );

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/jobs");
        request.addHeader(TenantScopeFilter.TENANT_HEADER, "2");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<Long> capturedTenant = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) -> capturedTenant.set(tenantContext.getTenantId()));

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(capturedTenant.get()).isEqualTo(2L);
        assertThat(tenantContext.getTenantId()).isNull();
    }

    @Test
    void rejectsUnauthorizedTenantSelection() throws Exception {
        TenantScopeFilter filter = new TenantScopeFilter(tenantContext);
        AuthenticatedAdmin principal = new AuthenticatedAdmin(1L, "admin", Set.of(1L));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "token")
        );

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/jobs");
        request.addHeader(TenantScopeFilter.TENANT_HEADER, "3");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(403);
    }
}
