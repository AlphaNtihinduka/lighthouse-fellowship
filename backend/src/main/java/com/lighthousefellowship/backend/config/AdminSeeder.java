package com.lighthousefellowship.backend.config;

import com.lighthousefellowship.backend.model.AdminUser;
import com.lighthousefellowship.backend.model.enums.AdminRole;
import com.lighthousefellowship.backend.repository.AdminUserRepository;
import com.lighthousefellowship.backend.service.impl.AuthServiceImpl;
import com.lighthousefellowship.backend.service.support.EmailMasker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * The super admin comes from .env: SUPER_ADMIN_EMAIL, SUPER_ADMIN_PASSWORD and
 * SUPER_ADMIN_DISPLAY_NAME (the older ADMIN_SEED_* names still work). There is no
 * self-registration; the super admin creates every other admin in the dashboard.
 *
 * On startup the account is created if no admin with that email exists, or promoted to
 * SUPER_ADMIN if it exists with another role. An existing password is never overwritten,
 * so the values can stay in .env after the super admin changes their password. Missing
 * values mean no seeding (with a warning), not a crash. The password is never logged.
 */
@Component
@Slf4j
public class AdminSeeder implements ApplicationRunner {

    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_PASSWORD_BYTES = 72;

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String email;
    private final String password;
    private final String displayName;

    public AdminSeeder(
            AdminUserRepository adminUserRepository,
            PasswordEncoder passwordEncoder,
            Clock clock,
            @Value("${app.super-admin.email:}") String email,
            @Value("${app.super-admin.password:}") String password,
            @Value("${app.super-admin.display-name:}") String displayName
    ) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.email = AuthServiceImpl.normalizeEmail(email);
        this.password = password;
        this.displayName = displayName == null ? "" : displayName.strip();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email == null || email.isEmpty() || password == null || password.isEmpty()) {
            log.warn("SUPER_ADMIN_EMAIL / SUPER_ADMIN_PASSWORD not set: no super admin seeded");
            return;
        }

        Optional<AdminUser> existing = adminUserRepository.findByEmail(email);
        if (existing.isPresent()) {
            AdminUser adminUser = existing.get();
            if (adminUser.getRole() != AdminRole.SUPER_ADMIN) {
                adminUser.setRole(AdminRole.SUPER_ADMIN);
                adminUserRepository.save(adminUser);
                log.info("Promoted {} to super admin adminId={}", EmailMasker.mask(email), adminUser.getId());
            } else {
                log.info("Super admin {} already exists; leaving it unchanged", EmailMasker.mask(email));
            }
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH || password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            log.warn("SUPER_ADMIN_PASSWORD must be {} to {} bytes long: no super admin seeded",
                    MIN_PASSWORD_LENGTH, MAX_PASSWORD_BYTES);
            return;
        }

        AdminUser adminUser = new AdminUser();
        adminUser.setId(UUID.randomUUID());
        adminUser.setEmail(email);
        adminUser.setPasswordHash(passwordEncoder.encode(password));
        adminUser.setDisplayName(displayName.isEmpty() ? "Super admin" : displayName);
        adminUser.setRole(AdminRole.SUPER_ADMIN);
        adminUser.setTokenVersion(0);
        adminUser.setMustChangePassword(false);
        adminUser.setCreatedAt(Instant.now(clock));
        adminUserRepository.save(adminUser);

        log.info("Seeded super admin {} adminId={}", EmailMasker.mask(email), adminUser.getId());
    }
}
