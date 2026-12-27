package com.nitai.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import com.nitai.repository.LocalAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
    "server.address=127.0.0.1",
    "app.rate-limit.auth-per-minute=100",
    "spring.datasource.url=jdbc:h2:mem:local_auth_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "security.local.bootstrap.username=devuser",
    "security.local.bootstrap.password=password123"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class LocalDevelopmentAuthenticationIntegrationTest {

    private static final String TEST_PASSWORD = "test-only-password-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LocalAccountRepository accounts;

    @Test
    void registersDatabaseAccountLogsInAndRevokesSessionOnLogout() throws Exception {
        String username = uniqueUsername();
        MvcResult registration = mockMvc.perform(post("/api/v1/auth/local/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationBody(username, "Database Test User", TEST_PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.displayName").value("Database Test User"))
                .andReturn();

        var storedAccount = accounts.findByUsernameIgnoreCase(username).orElseThrow();
        assertThat(storedAccount.getPasswordHash()).isNotEqualTo(TEST_PASSWORD).startsWith("$2");

        MvcResult login = mockMvc.perform(post("/api/v1/auth/local/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(username.toUpperCase(Locale.ROOT), TEST_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn();

        String token = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
        String bearer = "Bearer " + token;

        mockMvc.perform(get("/api/v1/auth/local/session")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Database Test User"))
                .andExpect(jsonPath("$.expiresIn").isNumber());

        mockMvc.perform(get("/api/v1/messages"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/local/logout")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/auth/local/session")
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isUnauthorized());

        String registrationToken = JsonPath.read(registration.getResponse().getContentAsString(), "$.accessToken");
        mockMvc.perform(post("/api/v1/auth/local/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + registrationToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void rejectsInvalidCredentialsWeakPasswordsAndDuplicateAccounts() throws Exception {
        String username = uniqueUsername();
        mockMvc.perform(post("/api/v1/auth/local/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(username, TEST_PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        mockMvc.perform(post("/api/v1/auth/local/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationBody(username, "Test User", "short")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/auth/local/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationBody(username, "Test User", TEST_PASSWORD)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/local/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(username, "wrong-test-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The username or password is incorrect."));

        mockMvc.perform(post("/api/v1/auth/local/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationBody(username.toUpperCase(Locale.ROOT), "Duplicate User", TEST_PASSWORD)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACCOUNT_EXISTS"));
    }

    @Test
    void bootstrapsConfiguredAccountIntoTheDatabaseAndAuthenticatesFromItsHash() throws Exception {
        var account = accounts.findByUsernameIgnoreCase("devuser").orElseThrow();
        assertThat(account.getPasswordHash()).isNotEqualTo("password123").startsWith("$2");

        mockMvc.perform(post("/api/v1/auth/local/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("Devuser", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("devuser"));
    }

    @Test
    void resetsLocalAccountPasswordAfterVerifyingCurrentPassword() throws Exception {
        String username = uniqueUsername();
        String initialPassword = "InitialPassword-123!";
        String updatedPassword = "UpdatedPassword-456!";

        mockMvc.perform(post("/api/v1/auth/local/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registrationBody(username, "Reset User", initialPassword)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/local/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"currentPassword\":\"wrong-pass\",\"newPassword\":\"" + updatedPassword + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        mockMvc.perform(post("/api/v1/auth/local/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"currentPassword\":\"" + initialPassword + "\",\"newPassword\":\"" + updatedPassword + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));

        mockMvc.perform(post("/api/v1/auth/local/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(username, initialPassword)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/local/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(username, updatedPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));
    }

    private String uniqueUsername() {
        return "auth-" + UUID.randomUUID().toString().replace("-", "");
    }

    private String loginBody(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private String registrationBody(String username, String displayName, String password) {
        return "{\"username\":\"" + username + "\",\"displayName\":\"" + displayName
                + "\",\"password\":\"" + password + "\"}";
    }
}
