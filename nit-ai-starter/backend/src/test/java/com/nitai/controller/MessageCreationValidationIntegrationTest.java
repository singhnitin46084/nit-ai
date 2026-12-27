package com.nitai.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.nitai.entity.Message;
import com.nitai.repository.MessageRepository;
import com.nitai.security.TestOwnerRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MessageCreationValidationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MessageRepository messageRepository;

    @BeforeEach
    void clearMessages() {
        messageRepository.deleteAll();
    }

    @Test
    void createsMessageWithServerOwnedFieldsAndMaximumAllowedLengths() throws Exception {
        String sender = "s".repeat(100);
        String channel = "c".repeat(50);
        String messageText = "m".repeat(10_000);
        String request = """
                {"sender":"%s","channel":"%s","messageText":"%s"}
                """.formatted(sender, channel, messageText);

        mockMvc.perform(post("/api/v1/messages")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        Message stored = messageRepository.findAll().getFirst();
        assertThat(stored.getSender()).isEqualTo(sender);
        assertThat(stored.getChannel()).isEqualTo(channel);
        assertThat(stored.getMessageText()).isEqualTo(messageText);
        assertThat(stored.getDraft()).isNull();
        assertThat(stored.getStatus()).isEqualTo("PENDING");
        assertThat(stored.getCreatedAt()).isNotNull();
    }

    @Test
    void rejectsInvalidAndOversizedFieldsWithoutPersisting() throws Exception {
        String validFields = "\"sender\":\"Alice\",\"channel\":\"WhatsApp\",\"messageText\":\"Hello\"";
        List<String> invalidRequests = List.of(
                "{\"channel\":\"WhatsApp\",\"messageText\":\"Hello\"}",
                "{\"sender\":\"  \",\"channel\":\"WhatsApp\",\"messageText\":\"Hello\"}",
                "{\"sender\":\"Alice\",\"channel\":\" \",\"messageText\":\"Hello\"}",
                "{\"sender\":\"Alice\",\"channel\":\"WhatsApp\",\"messageText\":\"  \"}",
                "{\"sender\":\"" + "s".repeat(101) + "\",\"channel\":\"WhatsApp\",\"messageText\":\"Hello\"}",
                "{\"sender\":\"Alice\",\"channel\":\"" + "c".repeat(51) + "\",\"messageText\":\"Hello\"}",
                "{\"sender\":\"Alice\",\"channel\":\"WhatsApp\",\"messageText\":\"" + "m".repeat(10_001) + "\"}",
                "{" + validFields);

        for (String request : invalidRequests) {
            mockMvc.perform(post("/api/v1/messages")
                            .with(TestOwnerRequest.authenticatedOwner())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(request))
                    .andExpect(status().isBadRequest());
        }

        assertThat(messageRepository.count()).isZero();
    }

    @Test
    void rejectsClientManagedFieldsInsteadOfPersistingThem() throws Exception {
        String request = """
                {
                  "sender": "Alice",
                  "channel": "WhatsApp",
                  "messageText": "Hello",
                  "id": 999,
                  "draft": "unreviewed",
                  "status": "APPROVED",
                  "createdAt": "2026-01-01T00:00:00"
                }
                """;

        mockMvc.perform(post("/api/v1/messages")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest());

        assertThat(messageRepository.count()).isZero();
    }

    @Test
    void validatesStatusUpdateRequestAndReturnsApiModel() throws Exception {
        Message message = new Message();
        message.setSender("Alice");
        message.setChannel("WhatsApp");
        message.setMessageText("Hello");
        message.setDraft("A tested draft.");
        Message saved = messageRepository.saveAndFlush(message);

        mockMvc.perform(patch("/api/v1/messages/{id}/status", saved.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "UNKNOWN"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/messages/{id}/status", saved.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "APPROVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void enforcesReviewTransitionsAndAllowsApprovalRevocation() throws Exception {
        Message message = new Message();
        message.setSender("Alice");
        message.setChannel("WhatsApp");
        message.setMessageText("Hello");
        Message saved = messageRepository.saveAndFlush(message);

        mockMvc.perform(patch("/api/v1/messages/{id}/status", saved.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "APPROVED"))
                .andExpect(status().isConflict());
        assertThat(messageRepository.findById(saved.getId()).orElseThrow().getStatus()).isEqualTo("PENDING");

        saved.setDraft("A tested draft.");
        messageRepository.saveAndFlush(saved);
        mockMvc.perform(patch("/api/v1/messages/{id}/status", saved.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "APPROVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(patch("/api/v1/messages/{id}/status", saved.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(patch("/api/v1/messages/{id}/status", saved.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "REJECTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mockMvc.perform(patch("/api/v1/messages/{id}/status", saved.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "APPROVED"))
                .andExpect(status().isConflict());
        assertThat(messageRepository.findById(saved.getId()).orElseThrow().getStatus()).isEqualTo("REJECTED");
    }
}
