package com.lighthousefellowship.backend.controller;

import com.lighthousefellowship.backend.dto.request.TesterSignupRequestDTO;
import com.lighthousefellowship.backend.service.TesterSignupService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Public: the tester form on the church website. Rate limited per IP (RateLimitingFilter).
@RestController
@RequestMapping("/api/testers")
@AllArgsConstructor
public class TesterSignupController {

    private final TesterSignupService testerSignupService;

    @PostMapping
    public ResponseEntity<Map<String, String>> signUp(@Valid @RequestBody TesterSignupRequestDTO request) {
        testerSignupService.signUp(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(Map.of("message", "Thank you! We will send you an invitation to test the app."));
    }
}
