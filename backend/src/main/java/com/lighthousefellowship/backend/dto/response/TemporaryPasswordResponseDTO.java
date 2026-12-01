package com.lighthousefellowship.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

// Returned once, when an admin is created or their password is reset. Only the hash is
// stored; the super admin passes this password on and the admin must change it.
@AllArgsConstructor
@NoArgsConstructor
@Data
public class TemporaryPasswordResponseDTO {

    private AdminUserResponseDTO admin;

    @ToString.Exclude
    private String temporaryPassword;
}
