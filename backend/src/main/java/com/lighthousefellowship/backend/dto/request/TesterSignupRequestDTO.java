package com.lighthousefellowship.backend.dto.request;

import com.lighthousefellowship.backend.model.enums.TesterPlatform;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Body of the public tester form (POST /api/testers).
@AllArgsConstructor
@NoArgsConstructor
@Data
public class TesterSignupRequestDTO {

    @Size(max = 120)
    private String name;

    // Format checked in TesterSignupServiceImpl after trimming: a pasted address often
    // carries a stray space.
    @NotBlank
    @Size(max = 254)
    private String email;

    @NotNull
    private TesterPlatform platform;

    @NotNull
    @AssertTrue(message = "must be accepted to sign up")
    private Boolean consent;

    // Honeypot: hidden on the form, so people leave it empty and simple bots fill it in.
    @Size(max = 200)
    private String website;
}
