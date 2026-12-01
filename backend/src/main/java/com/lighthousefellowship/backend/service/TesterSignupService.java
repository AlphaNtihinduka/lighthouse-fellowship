package com.lighthousefellowship.backend.service;

import com.lighthousefellowship.backend.dto.request.TesterSignupRequestDTO;
import com.lighthousefellowship.backend.dto.response.TesterSignupResponseDTO;

import java.util.List;
import java.util.UUID;

public interface TesterSignupService {

    // Public form. Answers the same way whether the email is new or already signed
    // up, so the form cannot be used to find out who signed up.
    void signUp(TesterSignupRequestDTO request);

    List<TesterSignupResponseDTO> listSignups();

    TesterSignupResponseDTO setInvited(UUID id, boolean invited);

    void deleteSignup(UUID id);
}
