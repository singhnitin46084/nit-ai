package com.nitai.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nitai.entity.ActivityEventType;
import com.nitai.entity.ActivityOutcome;
import com.nitai.repository.ActivityEventRepository;
import com.nitai.repository.MessageRepository;
import com.nitai.security.TestOwnerRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ActivityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private ActivityEventRepository activityEventRepository;

    @Test
    void reportsRealMessageActivityWithoutIncludingMessageContent() throws Exception {
        String secretMessageText = "Private test message body";
        MvcResult created = mockMvc.perform(post("/api/v1/messages")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sender":"Activity test","channel":"Email","messageText":"%s"}
                                """.formatted(secretMessageText)))
                .andExpect(status().isCreated())
                .andReturn();

        String correlationId = created.getResponse().getHeader("X-Correlation-ID");
        Long messageId = messageRepository.findAll().getFirst().getId();
        var createdEvent = activityEventRepository.findAll().getFirst();
        assertThat(createdEvent.getEventType()).isEqualTo(ActivityEventType.MESSAGE_CREATED);
        assertThat(createdEvent.getOutcome()).isEqualTo(ActivityOutcome.SUCCESS);
        assertThat(createdEvent.getMessageId()).isEqualTo(messageId);
        assertThat(createdEvent.getCorrelationId()).isEqualTo(correlationId);

        var message = messageRepository.findById(messageId).orElseThrow();
        message.setDraft("Reviewed draft.");
        messageRepository.saveAndFlush(message);
        mockMvc.perform(patch("/api/v1/messages/{id}/status", messageId)
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "APPROVED"))
                .andExpect(status().isOk());

        MvcResult report = mockMvc.perform(get("/api/v1/activity")
                        .with(TestOwnerRequest.authenticatedOwner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventType").value("MESSAGE_APPROVED"))
                .andExpect(jsonPath("$[0].outcome").value("SUCCESS"))
                .andExpect(jsonPath("$[0].messageId").value(messageId))
                .andReturn();

        String reportBody = report.getResponse().getContentAsString();
        assertThat(reportBody).doesNotContain(secretMessageText, "phoneNumber", "providerKey");
    }
}
