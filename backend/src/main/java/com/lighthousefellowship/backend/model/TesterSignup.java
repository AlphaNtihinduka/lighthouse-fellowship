package com.lighthousefellowship.backend.model;

import com.lighthousefellowship.backend.model.enums.TesterPlatform;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

// Someone who asked to test the app, from the public tester form (V2__tester_signup.sql).
@Entity
@Table(name = "tester_signup")
@AllArgsConstructor
@NoArgsConstructor
@Data
public class TesterSignup {

    @Id
    private UUID id;

    @Column(length = 120)
    private String name;

    @Column(nullable = false, length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TesterPlatform platform;

    @Column(nullable = false)
    private Instant consentAt;

    private Instant invitedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
