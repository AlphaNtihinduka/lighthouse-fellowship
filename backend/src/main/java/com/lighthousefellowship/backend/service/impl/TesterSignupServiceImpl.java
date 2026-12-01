package com.lighthousefellowship.backend.service.impl;

import com.lighthousefellowship.backend.dto.request.TesterSignupRequestDTO;
import com.lighthousefellowship.backend.dto.response.TesterSignupResponseDTO;
import com.lighthousefellowship.backend.exception.TesterSignupNotFoundException;
import com.lighthousefellowship.backend.exception.TesterSignupValidationException;
import com.lighthousefellowship.backend.mapper.TesterSignupMapper;
import com.lighthousefellowship.backend.model.TesterSignup;
import com.lighthousefellowship.backend.repository.TesterSignupRepository;
import com.lighthousefellowship.backend.service.TesterSignupService;
import com.lighthousefellowship.backend.service.support.EmailMasker;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Tester sign-ups from the public form on the church website (data-privacy-and-audit):
 * only name (optional), email, device and the consent time are kept; emails are masked
 * in logs; an admin deletes the sign-ups when testing ends.
 */
@Service
@AllArgsConstructor
@Slf4j
public class TesterSignupServiceImpl implements TesterSignupService {

    // Something@something.tld, no spaces: enough to catch typos; the store invitation
    // is the real check.
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final TesterSignupRepository testerSignupRepository;
    private final TesterSignupMapper testerSignupMapper;
    private final Clock clock;

    @Override
    @Transactional
    public void signUp(TesterSignupRequestDTO request) {
        if (request.getWebsite() != null && !request.getWebsite().isBlank()) {
            // Honeypot filled in: a bot. Answer as if it worked and keep nothing.
            log.info("Tester sign-up ignored: honeypot field filled");
            return;
        }

        String email = request.getEmail().strip().toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(email).matches()) {
            throw new TesterSignupValidationException("Enter a valid email address");
        }
        String name = request.getName() == null || request.getName().isBlank() ? null : request.getName().strip();
        Instant now = Instant.now(clock);

        TesterSignup existing = testerSignupRepository.findByEmailAndPlatform(email, request.getPlatform())
                .orElse(null);
        if (existing == null) {
            testerSignupRepository.save(
                    new TesterSignup(UUID.randomUUID(), name, email, request.getPlatform(), now, null, now));
            log.info("Tester sign-up created email={} platform={}", EmailMasker.mask(email), request.getPlatform());
            return;
        }

        // Signing up again refreshes the name and the consent time.
        if (name != null) {
            existing.setName(name);
        }
        existing.setConsentAt(now);
        testerSignupRepository.save(existing);
        log.info("Tester sign-up repeated email={} platform={}", EmailMasker.mask(email), request.getPlatform());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TesterSignupResponseDTO> listSignups() {
        return testerSignupRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(testerSignupMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public TesterSignupResponseDTO setInvited(UUID id, boolean invited) {
        TesterSignup signup = load(id);
        signup.setInvitedAt(invited ? Instant.now(clock) : null);
        return testerSignupMapper.toResponse(testerSignupRepository.save(signup));
    }

    @Override
    @Transactional
    public void deleteSignup(UUID id) {
        testerSignupRepository.delete(load(id));
        log.info("Tester sign-up deleted id={}", id);
    }

    private TesterSignup load(UUID id) {
        return testerSignupRepository.findById(id)
                .orElseThrow(() -> new TesterSignupNotFoundException("Tester sign-up not found"));
    }
}
