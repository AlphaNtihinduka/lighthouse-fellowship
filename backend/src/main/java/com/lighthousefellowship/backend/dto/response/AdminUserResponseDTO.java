package com.lighthousefellowship.backend.dto.response;

import com.lighthousefellowship.backend.model.enums.AdminRole;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

// An admin account as the super admin sees it in the Admins list.
@AllArgsConstructor
@NoArgsConstructor
@Data
public class AdminUserResponseDTO {

    private UUID id;
    private String email;
    private String displayName;
    private AdminRole role;
    // true until they have replaced their temporary password
    private boolean mustChangePassword;
    private Instant createdAt;
}
