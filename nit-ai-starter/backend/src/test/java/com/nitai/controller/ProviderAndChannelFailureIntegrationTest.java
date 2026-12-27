package com.nitai.controller;

import com.nitai.entity.Message;
import com.nitai.entity.OutboundAction;
import com.nitai.entity.OutboundActionState;
import com.nitai.repository.MessageRepository;
import com.nitai.repository.OutboundActionRepository;
import com.nitai.security.TestJwtTokens;
import com.nitai.security.TestOwnerRequest;
import com.nitai.support.MockRestClientConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "ai.providers.openai.api-key=",
        "ai.providers.anthropic.api-key=",
        "ai.providers.gemini.api-key=",
        "ai.providers.deepseek.api-key=",
        "ai.providers.perplexity.api-key=",
        "ai.providers.nvidia.api-key=test-nvidia-key",
        "ai.providers.nvidia.model=test-model",
        "channels.whatsapp.access-token=test-meta-token",
        "channels.whatsapp.phone-number-id=test-phone-number-id",
        "channels.whatsapp.graph-version=v22.0",
        "channels.twilio.account-sid=ACtest-account",
        "channels.twilio.auth-token=test-twilio-token",
        "channels.twilio.from-number=+14155550000"
})
@Import(MockRestClientConfiguration.class)
class ProviderAndChannelFailureIntegrationTest {

    private static final String NVIDIA_URL = "https://integrate.api.nvidia.com/v1/chat/completions";
    private static final String WHATSAPP_URL =
            "https://graph.facebook.com/v22.0/test-phone-number-id/messages";
    private static final String TWILIO_URL =
            "https://api.twilio.com/2010-04-01/Accounts/ACtest-account/Calls.json";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private OutboundActionRepository outboundActionRepository;

    @Autowired
    private MockRestServiceServer mockRestServiceServer;

    @BeforeEach
    void resetState() {
        outboundActionRepository.deleteAll();
        messageRepository.deleteAll();
        mockRestServiceServer.reset();
    }

    @Test
    void providerHttpFailureDoesNotPersistADraft() throws Exception {
        Message message = messageRepository.saveAndFlush(message("PENDING", null));
        mockRestServiceServer.expect(requestTo(NVIDIA_URL))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"simulated rate limit\"}"));

        mockMvc.perform(post("/api/v1/messages/{id}/draft", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("provider", "nvidia"))
                .andExpect(status().isBadGateway());

        assertUnchangedMessage(message.getId());
        mockRestServiceServer.verify();
    }

    @Test
    void unreachableAiProviderReturnsServiceUnavailableWithoutPersistingADraft() throws Exception {
        Message message = messageRepository.saveAndFlush(message("PENDING", null));
        mockRestServiceServer.expect(requestTo(NVIDIA_URL))
                .andRespond(request -> {
                    throw new ResourceAccessException("simulated network failure");
                });

        mockMvc.perform(post("/api/v1/messages/{id}/draft", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("provider", "nvidia"))
                .andExpect(status().isServiceUnavailable());

        assertUnchangedMessage(message.getId());
        mockRestServiceServer.verify();
    }

    @Test
    void emptyAiProviderResponseReturnsBadGatewayWithoutPersistingADraft() throws Exception {
        Message message = messageRepository.saveAndFlush(message("PENDING", null));
        mockRestServiceServer.expect(requestTo(NVIDIA_URL))
                .andRespond(withSuccess(
                        "{\"choices\":[{\"message\":{\"content\":\"\"}}]}",
                        MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/messages/{id}/draft", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .param("provider", "nvidia"))
                .andExpect(status().isBadGateway());

        assertUnchangedMessage(message.getId());
        mockRestServiceServer.verify();
    }

    @Test
    void whatsappHttpFailureReturnsBadGateway() throws Exception {
        Message message = messageRepository.saveAndFlush(message("APPROVED", "Approved draft"));
        mockRestServiceServer.expect(requestTo(WHATSAPP_URL))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"simulated provider rejection\"}"));

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "provider-failure-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isBadGateway());

        assertThat(action("WHATSAPP", "provider-failure-test-key-001").getState())
                .isEqualTo(OutboundActionState.FAILED);
        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "provider-failure-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isConflict());
        mockRestServiceServer.verify();
    }

    @Test
    void unreachableWhatsAppProviderReturnsServiceUnavailable() throws Exception {
        Message message = messageRepository.saveAndFlush(message("APPROVED", "Approved draft"));
        mockRestServiceServer.expect(requestTo(WHATSAPP_URL))
                .andRespond(request -> {
                    throw new ResourceAccessException("simulated network failure");
                });

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "provider-timeout-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isServiceUnavailable());

        assertThat(action("WHATSAPP", "provider-timeout-test-key-001").getState())
                .isEqualTo(OutboundActionState.UNKNOWN);
        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "provider-timeout-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.state").value("UNKNOWN"));
        mockRestServiceServer.verify();
    }

    @Test
    void whatsappResponseWithoutMessageReferenceReturnsBadGateway() throws Exception {
        Message message = messageRepository.saveAndFlush(message("APPROVED", "Approved draft"));
        mockRestServiceServer.expect(requestTo(WHATSAPP_URL))
                .andRespond(withSuccess("{\"messages\":[{}]}", MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/messages/{id}/whatsapp", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "provider-reference-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.actionState").value("UNKNOWN"));

        assertThat(action("WHATSAPP", "provider-reference-test-key-001").getState())
                .isEqualTo(OutboundActionState.UNKNOWN);

        mockRestServiceServer.verify();
    }

    @Test
    void twilioResponseWithoutCallReferenceReturnsBadGateway() throws Exception {
        Message message = messageRepository.saveAndFlush(message("APPROVED", "Approved draft"));
        mockRestServiceServer.expect(requestTo(TWILIO_URL))
                .andRespond(withSuccess("{\"sid\":\"\"}", MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/messages/{id}/call", message.getId())
                        .with(TestOwnerRequest.authenticatedOwner())
                        .header("Idempotency-Key", "provider-call-reference-test-key-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phoneNumber\":\"+14155552671\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.actionState").value("UNKNOWN"));

        mockRestServiceServer.verify();
    }

    @Test
    void providerStatusResponseNeverContainsCredentialValues() throws Exception {
        mockMvc.perform(get("/api/v1/ai/providers")
                        .with(TestOwnerRequest.authenticatedOwner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[5].configured").value(true))
                .andExpect(content().string(not(containsString("test-nvidia-key"))));
    }

    private void assertUnchangedMessage(Long id) {
        Message stored = messageRepository.findById(id).orElseThrow();
        assertThat(stored.getDraft()).isNull();
        assertThat(stored.getStatus()).isEqualTo("PENDING");
    }

    private OutboundAction action(String channel, String idempotencyKey) {
        return outboundActionRepository.findByRequestingOwnerAndChannelAndIdempotencyKey(
                TestJwtTokens.OWNER_SUBJECT, channel, idempotencyKey)
                .orElseThrow();
    }

    private Message message(String status, String draft) {
        Message message = new Message();
        message.setSender("Failure Test");
        message.setChannel("Test");
        message.setMessageText("A test message");
        message.setDraft(draft);
        message.setStatus(status);
        return message;
    }
}
