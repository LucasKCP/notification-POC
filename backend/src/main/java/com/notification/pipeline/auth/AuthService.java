package com.notification.pipeline.auth;

import jakarta.persistence.EntityNotFoundException;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public LoginResponse login(LoginRequest request) {
        AdminUser adminUser = adminUserRepository.findByUsername(request.username())
                .filter(user -> user.getStatus() == AdminUserStatus.ACTIVE)
                .orElseThrow(() -> new EntityNotFoundException("Invalid username or password"));

        if (!passwordEncoder.matches(request.password(), adminUser.getPasswordHash())) {
            throw new EntityNotFoundException("Invalid username or password");
        }

        return new LoginResponse(
                jwtService.issueToken(adminUser),
                adminUser.getId(),
                adminUser.getUsername(),
                toTenantOptions(adminUser)
        );
    }

    public MeResponse me(AuthenticatedAdmin admin) {
        AdminUser adminUser = adminUserRepository.findByUsername(admin.username())
                .orElseThrow(() -> new EntityNotFoundException("Admin not found"));
        return new MeResponse(adminUser.getId(), adminUser.getUsername(), toTenantOptions(adminUser));
    }

    private List<TenantOptionResponse> toTenantOptions(AdminUser adminUser) {
        return adminUser.getAllowedTenants().stream()
                .sorted(Comparator.comparing(tenant -> tenant.getName().toLowerCase()))
                .map(tenant -> new TenantOptionResponse(tenant.getId(), tenant.getCode(), tenant.getName()))
                .toList();
    }
}
