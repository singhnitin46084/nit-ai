package com.nitai.controller;

import com.nitai.entity.Message;
import com.nitai.entity.OutboundAction;
import com.nitai.repository.MessageRepository;
import com.nitai.security.TestOwnerRequest;
import com.nitai.repository.OutboundActionRepository;
import com.nitai.service.ChannelIntegrationService;
import com.nitai.service.ChannelIntegrationService.ChannelDispatchException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApprovedChannelIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private OutboundActionRepository outboundActionRepository;

    @MockitoBean
    private ChannelIntegrationService channelIntegrationService;

    @BeforeEach
    void clearMessages() {
        outboundActionRepository.deleteAll();
        messageRepository.deleteAll();
    }

    @Test
    void pendingMessageCannotBeSentAndRemainsPending() throws Exception {
        Message message = messageRepository.saveAndFlush(message("PENDING"));

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/messages/{id}/call", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isConflict());

        verifyNoInteractions(channelIntegrationService);
        assertThat(messageRepository.findById(message.getId()).orElseThrow().getStatus()).isEqualTo("PENDING");
    }

    @Test
    void rejectedMessageCannotBeSentOrCalled() throws Exception {
        Message message = message("REJECTED");
        message.setDraft("Rejected draft");
        message = messageRepository.saveAndFlush(message);

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/messages/{id}/call", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isConflict());

        verifyNoInteractions(channelIntegrationService);
    }

    @Test
    void approvedMessageWithoutDraftCannotBeSentOrCalled() throws Exception {
        Message message = messageRepository.saveAndFlush(message("APPROVED"));

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/messages/{id}/call", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isConflict());

        verifyNoInteractions(channelIntegrationService);
    }

    @Test
    void approvedMessageCanBeSentAndReturnsProviderReference() throws Exception {
        Message message = message("PENDING");
        message.setDraft("Approved draft");
        message = messageRepository.saveAndFlush(message);
        when(channelIntegrationService.sendWhatsApp("+14155552671", "Approved draft"))
                .thenReturn(Map.of("provider", "WhatsApp", "messageId", "test-message-id"));

        mockMvc.perform(patch("/api/v1/messages/{id}/status", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "APPROVED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SUCCEEDED"))
                .andExpect(jsonPath("$.providerReference").value("***age-id"))
                .andExpect(jsonPath("$.phoneNumber").doesNotExist());

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SUCCEEDED"));

        verify(channelIntegrationService, times(1)).sendWhatsApp("+14155552671", "Approved draft");
        assertThat(outboundActionRepository.count()).isEqualTo(1);
        assertThat(messageRepository.findById(message.getId()).orElseThrow().getStatus()).isEqualTo("APPROVED");
    }

    @Test
    void concurrentDuplicateRequestsReserveOnlyOneProviderDispatch() throws Exception {
        Message message = message("APPROVED");
        message.setDraft("Approved draft");
        message = messageRepository.saveAndFlush(message);
        Long messageId = message.getId();
        CountDownLatch providerEntered = new CountDownLatch(1);
        CountDownLatch finishProvider = new CountDownLatch(1);
        doAnswer(invocation -> {
            providerEntered.countDown();
            if (!finishProvider.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("test provider wait expired");
            }
            return Map.of("provider", "WhatsApp", "messageId", "concurrent-message-id");
        }).when(channelIntegrationService).sendWhatsApp("+14155552671", "Approved draft");

        var executor = Executors.newSingleThreadExecutor();
        try {
            var firstRequest = executor.submit(() -> mockMvc.perform(
                            post("/api/v1/messages/{id}/whatsapp", messageId)
                                    .with(TestOwnerRequest.authenticatedOwner())
                                    .header("Idempotency-Key", "concurrent-outbound-test-key-001")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"phoneNumber\":\"+14155552671\"}"))
                    .andReturn());
            assertThat(providerEntered.await(5, TimeUnit.SECONDS)).isTrue();

            mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", messageId)
                            .with(TestOwnerRequest.authenticatedOwner())
                            .header("Idempotency-Key", "concurrent-outbound-test-key-001")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"phoneNumber\":\"+14155552671\"}"))
                    .andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.state").value("DISPATCHING"));

            finishProvider.countDown();
            assertThat(firstRequest.get(5, TimeUnit.SECONDS).getResponse().getStatus()).isEqualTo(200);
            verify(channelIntegrationService, times(1)).sendWhatsApp("+14155552671", "Approved draft");
            assertThat(outboundActionRepository.count()).isEqualTo(1);
        } finally {
            finishProvider.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void unknownActionCanBeReconciledWithoutCallingProviderAgain() throws Exception {
        Message message = message("APPROVED");
        message.setDraft("Approved draft");
        message = messageRepository.saveAndFlush(message);
        when(channelIntegrationService.sendWhatsApp("+14155552671", "Approved draft"))
                .thenThrow(new ChannelDispatchException(
                        HttpStatus.SERVICE_UNAVAILABLE, "simulated timeout", true, "UPSTREAM_TIMEOUT"));

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "reconcile-outbound-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.actionState").value("UNKNOWN"));

        OutboundAction action = outboundActionRepository.findByRequestingOwnerAndChannelAndIdempotencyKey(
                "auth0|nitai-test-owner", "WHATSAPP", "reconcile-outbound-test-key-001").orElseThrow();
        mockMvc.perform(get("/api/v1/outbound-actions/unresolved")
                        .with(TestOwnerRequest.authenticatedOwner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].actionId").value(action.getId()))
                .andExpect(jsonPath("$[0].state").value("UNKNOWN"));
        mockMvc.perform(get("/api/v1/outbound-actions/{id}", action.getId())
                        .with(TestOwnerRequest.authenticatedOwner("auth0|another-owner")))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/outbound-actions/{id}/reconciliation", action.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"SUCCEEDED\",\"providerReference\":\"wamid.secret1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SUCCEEDED"))
                .andExpect(jsonPath("$.providerReference").value("***et1234"))
                .andExpect(header().exists("X-Correlation-ID"));

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "reconcile-outbound-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SUCCEEDED"));
        verify(channelIntegrationService, times(1)).sendWhatsApp("+14155552671", "Approved draft");
    }

    @Test
    void missingIdempotencyKeyIsRejectedBeforeCreatingAnAction() throws Exception {
        Message message = message("APPROVED");
        message.setDraft("Approved draft");
        message = messageRepository.saveAndFlush(message);

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isBadRequest());

        assertThat(outboundActionRepository.count()).isZero();
        verifyNoInteractions(channelIntegrationService);
    }

    @Test
    void revokedApprovalBlocksBothOutboundActions() throws Exception {
        Message message = message("PENDING");
        message.setDraft("Approved draft");
        message = messageRepository.saveAndFlush(message);

        mockMvc.perform(patch("/api/v1/messages/{id}/status", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "APPROVED"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/messages/{id}/status", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("value", "PENDING"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/messages/{id}/call", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "approved-channel-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isConflict());

        verifyNoInteractions(channelIntegrationService);
        assertThat(messageRepository.findById(message.getId()).orElseThrow().getStatus()).isEqualTo("PENDING");
    }

    private Message message(String status) {
        Message message = new Message();
        message.setSender("Integration Test");
        message.setChannel("Test");
        message.setMessageText("A test message");
        message.setStatus(status);
        return message;
    }
}
