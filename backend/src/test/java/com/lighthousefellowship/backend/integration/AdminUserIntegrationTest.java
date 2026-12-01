package com.lighthousefellowship.backend.integration;

import com.lighthousefellowship.backend.config.AdminSeeder;
import com.lighthousefellowship.backend.model.AdminUser;
import com.lighthousefellowship.backend.model.enums.AdminRole;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminUserIntegrationTest extends BaseIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static MockHttpServletRequestBuilder login(String email, String password) {
        String ip = uniqueIp();
        return post("/api/auth/login")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private JsonNode createAdminViaApi(String email) throws Exception {
        String body = mockMvc.perform(post("/api/admin/admins")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"displayName\":\"Maria\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(body);
    }

    private String tokenFor(String email, String password) throws Exception {
        String body = mockMvc.perform(login(email, password))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JSON.readTree(body).get("token").asString();
    }

    @Test
    void theSeededAdminIsTheSuperAdmin() throws Exception {
        mockMvc.perform(get("/api/admin/account").header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.mustChangePassword").value(false));
    }

    @Test
    void aNewAdminMustReplaceTheTemporaryPasswordBeforeDoingAnythingElse() throws Exception {
        JsonNode created = createAdminViaApi(" Maria@Example.com ");
        String temporaryPassword = created.get("temporaryPassword").asString();
        assertThat(temporaryPassword).hasSize(16);
        assertThat(created.get("admin").get("email").asString()).isEqualTo("maria@example.com");
        assertThat(created.get("admin").get("mustChangePassword").asBoolean()).isTrue();

        mockMvc.perform(login("maria@example.com", temporaryPassword))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin.mustChangePassword").value(true))
                .andExpect(jsonPath("$.admin.role").value("ADMIN"));
        String token = tokenFor("maria@example.com", temporaryPassword);

        // Until the password is changed: own account yes, everything else no.
        mockMvc.perform(get("/api/admin/account").header("Authorization", token)).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/notes").header("Authorization", token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/testers").header("Authorization", token)).andExpect(status().isForbidden());

        String changed = mockMvc.perform(patch("/api/admin/account/password")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + temporaryPassword + "\",\"newPassword\":\"marias-own-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin.mustChangePassword").value(false))
                .andReturn().getResponse().getContentAsString();
        String newToken = "Bearer " + JSON.readTree(changed).get("token").asString();

        mockMvc.perform(get("/api/admin/notes").header("Authorization", newToken)).andExpect(status().isOk());
        // An admin is not the super admin.
        mockMvc.perform(get("/api/admin/admins").header("Authorization", newToken)).andExpect(status().isForbidden());
    }

    @Test
    void anEmailCanOnlyHaveOneAdminAccount() throws Exception {
        createAdminViaApi("luca@example.com");

        mockMvc.perform(post("/api/admin/admins")
                        .header("Authorization", adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"LUCA@example.com\",\"displayName\":\"Luca\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void resettingAPasswordSignsTheAdminOutAndGivesANewTemporaryOne() throws Exception {
        JsonNode created = createAdminViaApi("anna@example.com");
        String adminId = created.get("admin").get("id").asString();
        String oldToken = tokenFor("anna@example.com", created.get("temporaryPassword").asString());

        String reset = mockMvc.perform(post("/api/admin/admins/" + adminId + "/reset-password")
                        .header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String newPassword = JSON.readTree(reset).get("temporaryPassword").asString();

        mockMvc.perform(get("/api/admin/account").header("Authorization", oldToken)).andExpect(status().isUnauthorized());
        mockMvc.perform(login("anna@example.com", newPassword))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin.mustChangePassword").value(true));
    }

    @Test
    void theSuperAdminCanRemoveAdminsButNotThemselves() throws Exception {
        String adminId = createAdminViaApi("paolo@example.com").get("admin").get("id").asString();

        mockMvc.perform(delete("/api/admin/admins/" + seedAdmin().getId()).header("Authorization", adminToken()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/admins/" + seedAdmin().getId() + "/reset-password")
                        .header("Authorization", adminToken()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/admin/admins/" + adminId).header("Authorization", adminToken()))
                .andExpect(status().isNoContent());
        assertThat(adminUserRepository.findByEmail("paolo@example.com")).isEmpty();
    }

    @Test
    void onlyTheSuperAdminManagesAdmins() throws Exception {
        AdminUser plainAdmin = createAdmin("plain-password-123");
        String token = "Bearer " + jwtService.generateAdminToken(plainAdmin).token();

        mockMvc.perform(get("/api/admin/admins").header("Authorization", token)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/admins")).andExpect(status().isUnauthorized());
    }

    @Test
    void theSeederPromotesAnExistingAdminToSuperAdmin() {
        AdminUser plainAdmin = createAdmin("plain-password-123");

        new AdminSeeder(adminUserRepository, passwordEncoder, clock,
                plainAdmin.getEmail(), "another-long-password", "Promoted").run(null);

        AdminUser promoted = adminUserRepository.findById(plainAdmin.getId()).orElseThrow();
        assertThat(promoted.getRole()).isEqualTo(AdminRole.SUPER_ADMIN);
        assertThat(promoted.getPasswordHash()).isEqualTo(plainAdmin.getPasswordHash());
        adminUserRepository.delete(promoted);
    }
}
