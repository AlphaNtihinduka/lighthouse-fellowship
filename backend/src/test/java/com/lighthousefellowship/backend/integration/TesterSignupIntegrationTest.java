package com.lighthousefellowship.backend.integration;

import com.lighthousefellowship.backend.model.TesterSignup;
import com.lighthousefellowship.backend.model.enums.TesterPlatform;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TesterSignupIntegrationTest extends BaseIntegrationTest {

    // A fresh IP per call by default, so the per-IP limit only matters where a test wants it.
    private static MockHttpServletRequestBuilder signUp(String body) {
        return signUp(uniqueIp(), body);
    }

    private static MockHttpServletRequestBuilder signUp(String ip, String body) {
        return post("/api/testers")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    @Test
    void anyoneCanSignUpAndTheEmailIsStoredLowercased() throws Exception {
        mockMvc.perform(signUp("""
                        {"name": " Maria ", "email": " Maria.Rossi@Gmail.com ", "platform": "ANDROID", "consent": true}
                        """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message").value("Thank you! We will send you an invitation to test the app."));

        List<TesterSignup> signups = testerSignupRepository.findAll();
        assertThat(signups).hasSize(1);
        assertThat(signups.get(0).getEmail()).isEqualTo("maria.rossi@gmail.com");
        assertThat(signups.get(0).getName()).isEqualTo("Maria");
        assertThat(signups.get(0).getPlatform()).isEqualTo(TesterPlatform.ANDROID);
        assertThat(signups.get(0).getConsentAt()).isEqualTo(START);
    }

    @Test
    void signingUpTwiceKeepsOneEntryPerDeviceAndAnswersTheSame() throws Exception {
        String body = """
                {"email": "joe@example.com", "platform": "IOS", "consent": true}
                """;
        mockMvc.perform(signUp(body)).andExpect(status().isAccepted());
        mockMvc.perform(signUp(body)).andExpect(status().isAccepted());
        mockMvc.perform(signUp("""
                        {"email": "joe@example.com", "platform": "ANDROID", "consent": true}
                        """))
                .andExpect(status().isAccepted());

        assertThat(testerSignupRepository.findAll()).extracting(TesterSignup::getPlatform)
                .containsExactlyInAnyOrder(TesterPlatform.IOS, TesterPlatform.ANDROID);
    }

    @Test
    void consentIsRequiredAndTheEmailMustBeValid() throws Exception {
        mockMvc.perform(signUp("""
                        {"email": "joe@example.com", "platform": "ANDROID", "consent": false}
                        """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(signUp("""
                        {"email": "not-an-email", "platform": "ANDROID", "consent": true}
                        """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(signUp("""
                        {"email": "joe@example.com", "platform": "WINDOWS", "consent": true}
                        """))
                .andExpect(status().isBadRequest());

        assertThat(testerSignupRepository.count()).isZero();
    }

    @Test
    void theHoneypotKeepsBotsOutWithoutTellingThem() throws Exception {
        mockMvc.perform(signUp("""
                        {"email": "bot@example.com", "platform": "ANDROID", "consent": true, "website": "http://spam"}
                        """))
                .andExpect(status().isAccepted());

        assertThat(testerSignupRepository.count()).isZero();
    }

    @Test
    void theFormIsLimitedPerIpToTenAnHour() throws Exception {
        String ip = uniqueIp();
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(signUp(ip, "{\"email\": \"t" + i + "@example.com\", \"platform\": \"ANDROID\", \"consent\": true}"))
                    .andExpect(status().isAccepted());
        }
        mockMvc.perform(signUp(ip, "{\"email\": \"t10@example.com\", \"platform\": \"ANDROID\", \"consent\": true}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void onlyAnAdminCanListMarkAndDeleteSignups() throws Exception {
        mockMvc.perform(signUp("""
                        {"name": "Maria", "email": "maria@example.com", "platform": "ANDROID", "consent": true}
                        """))
                .andExpect(status().isAccepted());
        String id = testerSignupRepository.findAll().get(0).getId().toString();

        mockMvc.perform(get("/api/admin/testers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/testers")).andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/admin/testers").header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("maria@example.com"))
                .andExpect(jsonPath("$[0].name").value("Maria"))
                .andExpect(jsonPath("$[0].platform").value("ANDROID"))
                .andExpect(jsonPath("$[0].invitedAt").doesNotExist());

        mockMvc.perform(patch("/api/admin/testers/" + id + "/invited")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"invited\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitedAt").value(START.toString()));

        mockMvc.perform(delete("/api/admin/testers/" + id).header("Authorization", adminToken()))
                .andExpect(status().isNoContent());
        assertThat(testerSignupRepository.count()).isZero();
        mockMvc.perform(delete("/api/admin/testers/" + id).header("Authorization", adminToken()))
                .andExpect(status().isNotFound());
    }
}
