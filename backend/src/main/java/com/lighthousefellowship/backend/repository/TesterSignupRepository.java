package com.lighthousefellowship.backend.repository;

import com.lighthousefellowship.backend.model.TesterSignup;
import com.lighthousefellowship.backend.model.enums.TesterPlatform;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TesterSignupRepository extends JpaRepository<TesterSignup, UUID> {

    Optional<TesterSignup> findByEmailAndPlatform(String email, TesterPlatform platform);

    List<TesterSignup> findAllByOrderByCreatedAtDesc();
}
