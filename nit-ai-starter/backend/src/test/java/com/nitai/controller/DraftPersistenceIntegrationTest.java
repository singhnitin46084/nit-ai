package com.nitai.controller;

import com.nitai.entity.Message;
import com.nitai.repository.MessageRepository;
import com.nitai.security.TestOwnerRequest;
import com.nitai.service.AiProviderService;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DraftPersistenceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MessageRepository messageRepository;

    @MockitoBean
    private AiProviderService aiProviderService;

    @Test
    void generatedDraftIsPersistedAndReturnedInPendingState() throws Exception {
        Message message = messageRepository.saveAndFlush(message("Draft integration"));
        when(aiProviderService.generateDraft(eq("nvidia"), anyString())).thenReturn("A tested draft.");

        mockMvc.perform(post("/api/v1/messages/{id}/draft", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("provider", "nvidia"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draft", is("A tested draft.")))
                .andExpect(jsonPath("$.status", is("PENDING")));

        mockMvc.perform(get("/api/v1/messages/{id}", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draft", is("A tested draft.")))
                .andExpect(jsonPath("$.status", is("PENDING")));
    }

    @Test
    void providerFailureDoesNotPersistASuccessShapedDraft() throws Exception {
        Message message = message("Provider failure");
        message.setStatus("APPROVED");
        message.setDraft("Previously approved draft.");
        message = messageRepository.saveAndFlush(message);
        when(aiProviderService.generateDraft(eq("nvidia"), anyString()))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "NVIDIA request failed"));

        mockMvc.perform(post("/api/v1/messages/{id}/draft", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("provider", "nvidia"))
                .andExpect(status().isBadGateway());

        Message stored = messageRepository.findById(message.getId()).orElseThrow();
        assertThat(stored.getDraft()).isEqualTo("Previously approved draft.");
        assertThat(stored.getStatus()).isEqualTo("PENDING");
    }

    @Test
    void regeneratingAnApprovedDraftReturnsTheMessageToPendingReview() throws Exception {
        Message message = message("Draft regeneration");
        message.setStatus("APPROVED");
        message.setDraft("Previously approved draft.");
        message = messageRepository.saveAndFlush(message);
        when(aiProviderService.generateDraft(eq("nvidia"), anyString())).thenReturn("Replacement draft.");

        mockMvc.perform(post("/api/v1/messages/{id}/draft", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("provider", "nvidia"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draft", is("Replacement draft.")))
                .andExpect(jsonPath("$.status", is("PENDING")));

        Message stored = messageRepository.findById(message.getId()).orElseThrow();
        assertThat(stored.getDraft()).isEqualTo("Replacement draft.");
        assertThat(stored.getStatus()).isEqualTo("PENDING");
    }

    @Test
    void rejectedMessageCannotGenerateAnotherDraft() throws Exception {
        Message message = message("Rejected draft");
        message.setStatus("REJECTED");
        message = messageRepository.saveAndFlush(message);

        mockMvc.perform(post("/api/v1/messages/{id}/draft", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("provider", "nvidia"))
                .andExpect(status().isConflict());
    }

    private Message message(String text) {
        Message message = new Message();
        message.setSender("Integration Test");
        message.setChannel("Test");
        message.setMessageText(text);
        return message;
    }
}
