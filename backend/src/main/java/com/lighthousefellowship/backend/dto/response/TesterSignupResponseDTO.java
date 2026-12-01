package com.lighthousefellowship.backend.dto.response;

import com.lighthousefellowship.backend.model.enums.TesterPlatform;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

// Admin view of a tester sign-up. Never returned by the public endpoint.
@AllArgsConstructor
@NoArgsConstructor
@Data
public class TesterSignupResponseDTO {

    private UUID id;
    private String name;
    private String email;
    private TesterPlatform platform;
    private Instant consentAt;
    private Instant invitedAt;
    private Instant createdAt;
}
