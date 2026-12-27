package com.anthony.engsoft.estimator.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
    "app.bootstrap-admin.username=test-admin",
    "app.bootstrap-admin.password=test-admin-password-123",
    "app.sso.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@AutoConfigureMockMvc
class SsoAuthenticationIntegrationTests {

    private static final byte[] SSO_SECRET = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void siteTicketExchangesForAppTokenAndAuthenticatesOnlySignedUsers() throws Exception {
        String ticket = createSiteTicket("anthony", "ADMIN", Instant.now().getEpochSecond() + 90);
        MvcResult exchange = mockMvc.perform(post("/api/sso/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("ticket", ticket))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isString())
            .andReturn();

        String accessToken = objectMapper.readTree(exchange.getResponse().getContentAsString())
            .get("token").asText();
        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("anthony"))
            .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(get("/api/me").header("Authorization", "Basic dGVzdC1hZG1pbjp0ZXN0"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredOrUnsignedTicketsAreRejectedAndUnauthenticatedUsersCannotEnter() throws Exception {
        String expired = createSiteTicket("cousin", "USER", Instant.now().getEpochSecond() - 1);
        mockMvc.perform(post("/api/sso/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("ticket", expired))))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/sso/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticket\":\"not-a-signed-ticket\"}"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/me"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"another-user\",\"password\":\"another-user-password\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void siteTicketCanOnlyBeExchangedOnce() throws Exception {
        String ticket = createSiteTicket("cousin", "USER", Instant.now().getEpochSecond() + 90);
        String requestBody = objectMapper.writeValueAsString(Map.of("ticket", ticket));

        mockMvc.perform(post("/api/sso/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/sso/exchange")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void applicationEntryHasNoPublicPasswordLoginForm() throws Exception {
        mockMvc.perform(get("/index.html"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
            .andExpect(content().string(org.hamcrest.Matchers.not(
                org.hamcrest.Matchers.containsString("login-form")
            )))
            .andExpect(content().string(org.hamcrest.Matchers.not(
                org.hamcrest.Matchers.containsString("Entrar na plataforma")
            )));
    }

    private String createSiteTicket(String username, String role, long expiresAt) throws Exception {
        long issuedAt = expiresAt < Instant.now().getEpochSecond()
            ? expiresAt - 90
            : Instant.now().getEpochSecond();
        String header = encode(Map.of("alg", "HS256", "typ", "JWT"));
        String claims = encode(Map.of(
            "iss", "https://anthonyengsoft.com.br",
            "aud", "project-estimator",
            "sub", username,
            "role", role,
            "iat", issuedAt,
            "exp", expiresAt,
            "jti", UUID.randomUUID().toString().replace("-", "")
        ));
        String content = header + "." + claims;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SSO_SECRET, "HmacSHA256"));
        return content + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(
            mac.doFinal(content.getBytes(StandardCharsets.US_ASCII))
        );
    }

    private String encode(Map<String, Object> value) throws Exception {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
            objectMapper.writeValueAsBytes(value)
        );
    }
}
