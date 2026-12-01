package com.lighthousefellowship.backend.service;

import com.lighthousefellowship.backend.dto.request.CreateAdminRequestDTO;
import com.lighthousefellowship.backend.dto.response.AdminUserResponseDTO;
import com.lighthousefellowship.backend.dto.response.TemporaryPasswordResponseDTO;
import com.lighthousefellowship.backend.service.support.AdminPrincipal;

import java.util.List;
import java.util.UUID;

// Admin accounts, managed by the super admin (SecurityConfig: /api/admin/admins/**).
public interface AdminUserService {

    List<AdminUserResponseDTO> listAdmins();

    TemporaryPasswordResponseDTO createAdmin(CreateAdminRequestDTO request);

    TemporaryPasswordResponseDTO resetPassword(UUID id);

    void deleteAdmin(UUID id, AdminPrincipal principal);
}
