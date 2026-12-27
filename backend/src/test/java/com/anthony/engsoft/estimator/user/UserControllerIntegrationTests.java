package com.anthony.engsoft.estimator.user;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest(properties = {
    "app.bootstrap-admin.username=test-admin",
    "app.bootstrap-admin.password=test-admin-password-123"
})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UserControllerIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @AfterAll
    void removeBootstrapAdmin() {
        userRepository.findByUsernameIgnoreCase("test-admin").ifPresent(userRepository::delete);
    }

    @Test
    @Transactional
    void adminCanCreateUserWithHashedPasswordAndDuplicateIsRejected() throws Exception {
        String username = "integration@user";
        String password = "user-password-123";
        String requestBody = """
            {"username":"integration@user","password":"user-password-123"}
            """;

        mockMvc.perform(post("/api/users")
                .with(httpBasic("test-admin", "test-admin-password-123"))
                .contentType("application/json")
                .content(requestBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.username").value(username))
            .andExpect(content().string(not(containsString(password))));

        AppUser createdUser = userRepository.findByUsernameIgnoreCase(username).orElseThrow();
        assertNotEquals(password, createdUser.getPasswordHash());
        assertTrue(passwordEncoder.matches(password, createdUser.getPasswordHash()));

        mockMvc.perform(get("/api/me").with(httpBasic(username, password)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value(username))
            .andExpect(jsonPath("$.role").value("USER"));

        mockMvc.perform(post("/api/users")
                .with(httpBasic(username, password))
                .contentType("application/json")
                .content("{\"username\":\"another-user\",\"password\":\"another-user-password\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users")
                .with(httpBasic("test-admin", "test-admin-password-123"))
                .contentType("application/json")
                .content(requestBody))
            .andExpect(status().isConflict());
    }

    @Test
    void userCreationRequiresAdministratorAuthentication() throws Exception {
        mockMvc.perform(post("/api/users")
                .contentType("application/json")
                .content("{\"username\":\"no-auth-user\",\"password\":\"user-password-123\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void frontendIsPublicAndApiReturnsJsonUnauthorizedWithoutBrowserChallenge() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/index.html"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));

        mockMvc.perform(get("/api/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(header().doesNotExist("WWW-Authenticate"));
    }
}
