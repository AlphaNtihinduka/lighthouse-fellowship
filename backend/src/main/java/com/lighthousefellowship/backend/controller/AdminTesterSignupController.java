package com.lighthousefellowship.backend.controller;

import com.lighthousefellowship.backend.dto.request.TesterInvitedRequestDTO;
import com.lighthousefellowship.backend.dto.response.TesterSignupResponseDTO;
import com.lighthousefellowship.backend.service.TesterSignupService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/testers")
@AllArgsConstructor
public class AdminTesterSignupController {

    private final TesterSignupService testerSignupService;

    @GetMapping
    public ResponseEntity<List<TesterSignupResponseDTO>> listSignups() {
        return ResponseEntity.ok(testerSignupService.listSignups());
    }

    // Marks whether the email has been added to the store's tester list.
    @PatchMapping("/{id}/invited")
    public ResponseEntity<TesterSignupResponseDTO> setInvited(
            @PathVariable UUID id,
            @Valid @RequestBody TesterInvitedRequestDTO request
    ) {
        return ResponseEntity.ok(testerSignupService.setInvited(id, request.getInvited()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSignup(@PathVariable UUID id) {
        testerSignupService.deleteSignup(id);
        return ResponseEntity.noContent().build();
    }
}
