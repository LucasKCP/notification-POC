package com.notification.pipeline.auth;

import com.notification.pipeline.common.StructuredLogContext;
import com.notification.pipeline.common.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class TenantScopeFilter extends OncePerRequestFilter {

    public static final String TENANT_HEADER = "X-Tenant-Id";

    private final TenantContext tenantContext;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/api/auth");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedAdmin admin) {
                String tenantHeader = request.getHeader(TENANT_HEADER);
                if (tenantHeader == null || tenantHeader.isBlank()) {
                    response.sendError(HttpStatus.BAD_REQUEST.value(), "X-Tenant-Id header is required");
                    return;
                }

                Long tenantId = Long.valueOf(tenantHeader);
                if (!admin.tenantIds().contains(tenantId)) {
                    response.sendError(HttpStatus.FORBIDDEN.value(), "Tenant is not assigned to the current admin");
                    return;
                }

                tenantContext.setTenantId(tenantId);
                try (StructuredLogContext ignored = StructuredLogContext.open().put("tenantId", tenantId)) {
                    filterChain.doFilter(request, response);
                }
                return;
            }

            filterChain.doFilter(request, response);
        } finally {
            tenantContext.clear();
        }
    }
}
