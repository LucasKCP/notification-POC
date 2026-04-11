package com.notification.pipeline.auth;

import com.notification.pipeline.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Set;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final AppProperties properties;
    private final SecretKey secretKey;

    public JwtService(AppProperties properties) {
        this.properties = properties;
        this.secretKey = Keys.hmacShaKeyFor(properties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String issueToken(AdminUser adminUser) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(properties.getJwt().getIssuer())
                .subject(adminUser.getUsername())
                .claim("adminUserId", adminUser.getId())
                .claim("tenantIds", adminUser.getAllowedTenants().stream().map(tenant -> tenant.getId()).toList())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.getJwt().getExpirationMinutes(), ChronoUnit.MINUTES)))
                .signWith(secretKey)
                .compact();
    }

    public AuthenticatedAdmin parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .requireIssuer(properties.getJwt().getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();

        Long adminUserId = claims.get("adminUserId", Long.class);
        List<?> rawTenantIds = claims.get("tenantIds", List.class);
        Set<Long> tenantIds = rawTenantIds.stream()
                .map(value -> ((Number) value).longValue())
                .collect(java.util.stream.Collectors.toSet());
        return new AuthenticatedAdmin(adminUserId, claims.getSubject(), tenantIds);
    }
}
