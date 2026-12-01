package com.lighthousefellowship.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// The super admin adds an admin; the server generates the temporary password.
@AllArgsConstructor
@NoArgsConstructor
@Data
public class CreateAdminRequestDTO {

    @NotBlank
    @Size(max = 254)
    private String email;

    @NotBlank
    @Size(max = 120)
    private String displayName;
}
