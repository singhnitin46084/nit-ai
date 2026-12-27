package com.nitai.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.ObjectMapper;
import com.nitai.config.TestSecurityConfiguration;
import com.nitai.security.TestOwnerRequest;
import com.nitai.security.TestJwtTokens;
import com.nitai.service.MessageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestSecurityConfiguration.class)
@SuppressWarnings("deprecation")
class ApiErrorHandlingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private MessageService messageService;

    @Test
    void returnsSafeRfc9457ValidationProblemWithCorrelationId() throws Exception {
        String privateValue = "private message must not echo";
        MvcResult result = mockMvc.perform(post("/api/v1/messages")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sender":" ","channel":"Email","messageText":"%s"}
                                """.formatted(privateValue)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.invalidParams[0].name").value("sender"))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        String correlationId = result.getResponse().getHeader("X-Correlation-ID");
        assertThat(correlationId).isNotBlank();
        assertThat(objectMapper.readTree(body).path("correlationId").asText()).isEqualTo(correlationId);
        assertThat(body).doesNotContain(privateValue);
    }

    @Test
    void returnsProblemDetailsForAuthenticationAndAuthorizationFailures() throws Exception {
        mockMvc.perform(get("/api/v1/messages"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(result -> assertThat(result.getResponse().getHeader("WWW-Authenticate")).isEqualTo("Bearer"));

        mockMvc.perform(get("/api/v1/messages")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtTokens.ownerToken("providers:read")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void normalizesMissingAndConflictingResourceErrors() throws Exception {
        when(messageService.getMessageById(404L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "unsafe internal detail"));
        mockMvc.perform(get("/api/v1/messages/404")
                        .with(TestOwnerRequest.authenticatedOwner()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("The requested resource was not found."));

        when(messageService.transitionReviewStatus(405L, "APPROVED"))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "unsafe internal detail"));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/v1/messages/405/status")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "APPROVED"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STATE_CONFLICT"))
                .andExpect(jsonPath("$.detail").value("The request conflicts with the current resource state."));
    }

    @Test
    void hidesUnexpectedExceptionDetailsAndReturnsCorrelationReference() throws Exception {
        when(messageService.getMessageById(500L))
                .thenThrow(new IllegalStateException("do-not-expose credentials or message content"));
        MvcResult result = mockMvc.perform(get("/api/v1/messages/500")
                        .with(TestOwnerRequest.authenticatedOwner()))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("do-not-expose", "credentials", "message content");
        assertThat(objectMapper.readTree(body).path("correlationId").asText())
                .isEqualTo(result.getResponse().getHeader("X-Correlation-ID"));
    }
}
