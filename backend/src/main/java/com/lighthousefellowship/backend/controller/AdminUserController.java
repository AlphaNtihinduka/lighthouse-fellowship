package com.lighthousefellowship.backend.controller;

import com.lighthousefellowship.backend.dto.request.CreateAdminRequestDTO;
import com.lighthousefellowship.backend.dto.response.AdminUserResponseDTO;
import com.lighthousefellowship.backend.dto.response.TemporaryPasswordResponseDTO;
import com.lighthousefellowship.backend.service.AdminUserService;
import com.lighthousefellowship.backend.service.support.AdminPrincipal;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

// Super admin only (SecurityConfig).
@RestController
@RequestMapping("/api/admin/admins")
@AllArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public ResponseEntity<List<AdminUserResponseDTO>> listAdmins() {
        return ResponseEntity.ok(adminUserService.listAdmins());
    }

    @PostMapping
    public ResponseEntity<TemporaryPasswordResponseDTO> createAdmin(@Valid @RequestBody CreateAdminRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminUserService.createAdmin(request));
    }

    @PostMapping("/{id}/reset-password")
    public ResponseEntity<TemporaryPasswordResponseDTO> resetPassword(@PathVariable UUID id) {
        return ResponseEntity.ok(adminUserService.resetPassword(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAdmin(
            @PathVariable UUID id,
            @AuthenticationPrincipal AdminPrincipal principal
    ) {
        adminUserService.deleteAdmin(id, principal);
        return ResponseEntity.noContent().build();
    }
}
