package com.nitai.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import com.nitai.config.TestSecurityConfiguration;
import com.nitai.security.TestJwtTokens;
import com.nitai.service.AiProviderService;
import com.nitai.service.ChannelIntegrationService;
import com.nitai.service.MessageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestSecurityConfiguration.class)
class ApiSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private AiProviderService aiProviderService;

    @MockitoBean
    private ChannelIntegrationService channelIntegrationService;

    @Test
    void rejectsUnauthenticatedApiRequestsBeforeCallingTheService() throws Exception {
        mockMvc.perform(get("/api/v1/messages"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(messageService);
    }

    @Test
    void requiresAuthenticationForEveryMessageProviderAndChannelRoute() throws Exception {
        List<MockHttpServletRequestBuilder> requests = List.of(
                get("/api/v1/messages"),
                get("/api/v1/messages/1"),
                post("/api/v1/messages").contentType(MediaType.APPLICATION_JSON).content("{}"),
                delete("/api/v1/messages/1"),
                patch("/api/v1/messages/1/status").param("value", "APPROVED"),
                post("/api/v1/messages/1/draft"),
                get("/api/v1/ai/providers"),
                post("/api/v1/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"nvidia\",\"messages\":[{\"role\":\"user\",\"content\":\"Hello\"}]}"),
                post("/api/v1/auth/local/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"test-user\",\"displayName\":\"Test\",\"password\":\"test-only-password\"}"),
                post("/api/v1/auth/local/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"test-user\",\"password\":\"test-only-password\"}"),
                get("/api/v1/channels/status"),
                get("/api/v1/activity"),
                post("/api/v1/messages/1/whatsapp").contentType(MediaType.APPLICATION_JSON).content("{}"),
                post("/api/v1/messages/1/call").contentType(MediaType.APPLICATION_JSON).content("{}"));

        for (MockHttpServletRequestBuilder request : requests) {
            mockMvc.perform(request).andExpect(status().isUnauthorized());
        }

        verifyNoInteractions(messageService, aiProviderService, channelIntegrationService);
    }

    @Test
    void allowsTheConfiguredOwnerWithTheRequiredScope() throws Exception {
        when(messageService.getAllMessages()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/messages")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TestJwtTokens.ownerToken("messages:read"))))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString()).isEqualTo("[]"));
    }

    @Test
    void rejectsTokensWithInvalidSignature() throws Exception {
        assertUnauthorized(TestJwtTokens.tokenFromUntrustedKey("messages:read"));
        verifyNoInteractions(messageService);
    }

    @Test
    void rejectsExpiredTokens() throws Exception {
        assertUnauthorized(TestJwtTokens.token(
                TestJwtTokens.OWNER_SUBJECT,
                TestJwtTokens.ISSUER,
                TestJwtTokens.AUDIENCE,
                "messages:read",
                Instant.now().minusSeconds(60)));
        verifyNoInteractions(messageService);
    }

    @Test
    void rejectsTokensWithWrongIssuer() throws Exception {
        assertUnauthorized(TestJwtTokens.token(
                TestJwtTokens.OWNER_SUBJECT,
                "https://wrong-issuer.test/",
                TestJwtTokens.AUDIENCE,
                "messages:read",
                Instant.now().plusSeconds(300)));
        verifyNoInteractions(messageService);
    }

    @Test
    void rejectsTokensWithWrongAudience() throws Exception {
        assertUnauthorized(TestJwtTokens.token(
                TestJwtTokens.OWNER_SUBJECT,
                TestJwtTokens.ISSUER,
                "wrong-api",
                "messages:read",
                Instant.now().plusSeconds(300)));
        verifyNoInteractions(messageService);
    }

    @Test
    void rejectsTokensForAnotherSubject() throws Exception {
        assertUnauthorized(TestJwtTokens.token(
                "auth0|another-owner",
                TestJwtTokens.ISSUER,
                TestJwtTokens.AUDIENCE,
                "messages:read",
                Instant.now().plusSeconds(300)));
        verifyNoInteractions(messageService);
    }

    @Test
    void deniesAValidOwnerTokenWithoutTheRouteScope() throws Exception {
        mockMvc.perform(get("/api/v1/messages")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TestJwtTokens.ownerToken("providers:read"))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(messageService);
    }

    @Test
    void requiresTheActivityReadScopeForActivityReports() throws Exception {
        mockMvc.perform(get("/api/v1/activity")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TestJwtTokens.ownerToken("messages:read"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/activity")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TestJwtTokens.ownerToken("activity:read"))))
                .andExpect(status().isOk());
    }

    @Test
    void requiresTheProviderChatScopeAndAllowsTheConfiguredOwner() throws Exception {
        String requestBody = "{\"provider\":\"nvidia\",\"messages\":[{\"role\":\"user\",\"content\":\"Hello\"}]}";
        when(aiProviderService.chat(
                org.mockito.ArgumentMatchers.eq("nvidia"),
                org.mockito.ArgumentMatchers.anyList()))
                .thenReturn("Hello from the test provider.");

        mockMvc.perform(post("/api/v1/ai/chat")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TestJwtTokens.ownerToken("providers:read")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/ai/chat")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TestJwtTokens.ownerToken("providers:chat")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("Hello from the test provider."));
    }

    @Test
    void keepsHealthPublicAndAllowsOnlyConfiguredCorsOrigins() throws Exception {
        mockMvc.perform(get("/api/v1/health")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Permissions-Policy", "camera=(), microphone=(), geolocation=()"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                        org.hamcrest.Matchers.containsString("X-Correlation-ID")));

        mockMvc.perform(get("/api/v1/health/ready"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.status").value("UP"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.database").value("READY"));

        mockMvc.perform(options("/api/v1/messages")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));

        mockMvc.perform(get("/api/v1/health/ready"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.status").value("UP"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.database").value("READY"));

        mockMvc.perform(options("/api/v1/messages")
                        .header(HttpHeaders.ORIGIN, "https://untrusted.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden());
    }

    private void assertUnauthorized(String token) throws Exception {
        mockMvc.perform(get("/api/v1/messages")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
