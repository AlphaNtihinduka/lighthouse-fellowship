package com.lighthousefellowship.backend.service.impl;

import com.lighthousefellowship.backend.dto.request.CreateAdminRequestDTO;
import com.lighthousefellowship.backend.dto.response.AdminUserResponseDTO;
import com.lighthousefellowship.backend.dto.response.TemporaryPasswordResponseDTO;
import com.lighthousefellowship.backend.exception.AdminUserChangeNotAllowedException;
import com.lighthousefellowship.backend.exception.AdminUserNotFoundException;
import com.lighthousefellowship.backend.exception.DuplicateAdminEmailException;
import com.lighthousefellowship.backend.mapper.AdminUserMapper;
import com.lighthousefellowship.backend.model.AdminUser;
import com.lighthousefellowship.backend.model.enums.AdminRole;
import com.lighthousefellowship.backend.repository.AdminUserRepository;
import com.lighthousefellowship.backend.service.AdminUserService;
import com.lighthousefellowship.backend.service.support.AdminPrincipal;
import com.lighthousefellowship.backend.service.support.EmailMasker;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The super admin adds and removes admins. A new admin (or one whose password is reset)
 * gets a random temporary password, returned once and stored only as a BCrypt hash, and
 * must choose their own password at the next sign-in (AdminPrincipal, SecurityConfig).
 * The super admin account itself comes from .env and cannot be changed here.
 */
@Service
@AllArgsConstructor
@Slf4j
public class AdminUserServiceImpl implements AdminUserService {

    // No look-alike characters (0/O, 1/l/I), so it can be read out or typed from a note.
    private static final String PASSWORD_ALPHABET = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int TEMPORARY_PASSWORD_LENGTH = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminUserMapper adminUserMapper;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<AdminUserResponseDTO> listAdmins() {
        return adminUserRepository.findAllByOrderByCreatedAtAsc().stream()
                .map(adminUserMapper::toAdminUserResponse)
                .toList();
    }

    @Override
    @Transactional
    public TemporaryPasswordResponseDTO createAdmin(CreateAdminRequestDTO request) {
        String email = AuthServiceImpl.normalizeEmail(request.getEmail());
        if (!email.contains("@")) {
            throw new AdminUserChangeNotAllowedException("Enter a valid email address");
        }
        if (adminUserRepository.existsByEmail(email)) {
            throw new DuplicateAdminEmailException("There is already an admin with this email");
        }

        String temporaryPassword = newTemporaryPassword();
        AdminUser adminUser = new AdminUser();
        adminUser.setId(UUID.randomUUID());
        adminUser.setEmail(email);
        adminUser.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        adminUser.setDisplayName(request.getDisplayName().strip());
        adminUser.setRole(AdminRole.ADMIN);
        adminUser.setTokenVersion(0);
        adminUser.setMustChangePassword(true);
        adminUser.setCreatedAt(Instant.now(clock));
        AdminUser saved = adminUserRepository.save(adminUser);

        log.info("Admin created {} adminId={}", EmailMasker.mask(email), saved.getId());
        return new TemporaryPasswordResponseDTO(adminUserMapper.toAdminUserResponse(saved), temporaryPassword);
    }

    // For an admin who forgot their password: a new temporary one, and every session of
    // theirs is signed out (token_version).
    @Override
    @Transactional
    public TemporaryPasswordResponseDTO resetPassword(UUID id) {
        AdminUser adminUser = loadManagedAdmin(id, "reset");
        String temporaryPassword = newTemporaryPassword();
        adminUser.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        adminUser.setTokenVersion(adminUser.getTokenVersion() + 1);
        adminUser.setMustChangePassword(true);
        AdminUser saved = adminUserRepository.save(adminUser);

        log.info("Admin password reset adminId={}", saved.getId());
        return new TemporaryPasswordResponseDTO(adminUserMapper.toAdminUserResponse(saved), temporaryPassword);
    }

    // Notes they wrote stay (sermon_note.created_by is set to null).
    @Override
    @Transactional
    public void deleteAdmin(UUID id, AdminPrincipal principal) {
        if (id.equals(principal.id())) {
            throw new AdminUserChangeNotAllowedException("You cannot remove your own account");
        }
        AdminUser adminUser = loadManagedAdmin(id, "removed");
        adminUserRepository.delete(adminUser);
        log.info("Admin removed adminId={}", id);
    }

    private AdminUser loadManagedAdmin(UUID id, String action) {
        AdminUser adminUser = adminUserRepository.findById(id)
                .orElseThrow(() -> new AdminUserNotFoundException("Admin not found"));
        if (adminUser.getRole() == AdminRole.SUPER_ADMIN) {
            throw new AdminUserChangeNotAllowedException(
                    "The super admin comes from the server settings and cannot be " + action + " here");
        }
        return adminUser;
    }

    private static String newTemporaryPassword() {
        StringBuilder password = new StringBuilder(TEMPORARY_PASSWORD_LENGTH);
        for (int index = 0; index < TEMPORARY_PASSWORD_LENGTH; index++) {
            password.append(PASSWORD_ALPHABET.charAt(RANDOM.nextInt(PASSWORD_ALPHABET.length())));
        }
        return password.toString();
    }
}
