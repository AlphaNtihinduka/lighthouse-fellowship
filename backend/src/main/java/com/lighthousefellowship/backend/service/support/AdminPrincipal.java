package com.lighthousefellowship.backend.service.support;

import com.lighthousefellowship.backend.model.AdminUser;
import com.lighthousefellowship.backend.model.enums.AdminRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.UUID;

// The authenticated caller on /api/admin/**, built by JwtAuthenticationFilter from
// the admin_user row (not from token claims), so the role always reflects the
// database. Phase 5 adds a separate VisitorPrincipal; the two are never interchangeable.
//
// Authorities (SecurityConfig decides what each may do):
// * ROLE_PASSWORD_CHANGE_REQUIRED only, while the admin still has a temporary password:
//   they can read their account and change the password, nothing else;
// * ROLE_ADMIN for an admin;
// * ROLE_ADMIN and ROLE_SUPER_ADMIN for the super admin.
public record AdminPrincipal(UUID id, String email, String displayName, List<GrantedAuthority> authorities) {

    public static final String PASSWORD_CHANGE_REQUIRED = "PASSWORD_CHANGE_REQUIRED";

    public static AdminPrincipal from(AdminUser adminUser) {
        return new AdminPrincipal(
                adminUser.getId(),
                adminUser.getEmail(),
                adminUser.getDisplayName(),
                authoritiesOf(adminUser)
        );
    }

    private static List<GrantedAuthority> authoritiesOf(AdminUser adminUser) {
        if (adminUser.isMustChangePassword()) {
            return List.of(new SimpleGrantedAuthority("ROLE_" + PASSWORD_CHANGE_REQUIRED));
        }
        if (adminUser.getRole() == AdminRole.SUPER_ADMIN) {
            return List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
        }
        return List.of(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
