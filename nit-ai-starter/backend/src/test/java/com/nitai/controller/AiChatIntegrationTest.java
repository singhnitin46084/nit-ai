package com.nitai.controller;

import com.nitai.security.TestOwnerRequest;
import com.nitai.config.TestSecurityConfiguration;
import com.nitai.support.MockRestClientConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "ai.providers.nvidia.api-key=test-nvidia-key",
    "ai.providers.nvidia.model=test/nvidia-model",
    "ai.providers.anthropic.api-key=test-anthropic-key",
    "ai.providers.anthropic.model=test-anthropic-model",
    "ai.providers.gemini.api-key=test-gemini-key",
    "ai.providers.gemini.model=test-gemini-model"
})
@Import({TestSecurityConfiguration.class, MockRestClientConfiguration.class})
class AiChatIntegrationTest {

    private static final String NVIDIA_CHAT_URL =
            "https://integrate.api.nvidia.com/v1/chat/completions";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MockRestServiceServer mockRestServiceServer;

    @BeforeEach
    void resetMockProvider() {
        mockRestServiceServer.reset();
    }

    @Test
    void sendsConversationToConfiguredNvidiaModelAndReturnsProviderText() throws Exception {
        mockRestServiceServer.expect(requestTo(NVIDIA_CHAT_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-nvidia-key"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.model").value("test/nvidia-model"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.stream").value(false))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.messages[1].role").value("user"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.messages[1].content[0].text").value("How do I stop a process?"))
                .andRespond(withSuccess(
                        "{\"choices\":[{\"message\":{\"content\":\"Use the kill command with the process ID.\"}}]}",
                        MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/ai/chat")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "provider": "nvidia",
                                  "messages": [
                                    {"role": "user", "content": "How do I stop a process?"},
                                    {"role": "assistant", "content": "Which operating system?"},
                                    {"role": "user", "content": "Linux"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("nvidia"))
                .andExpect(jsonPath("$.reply").value("Use the kill command with the process ID."));

        mockRestServiceServer.verify();
    }

    @Test
    void includesWebSearchCapabilityInSystemPromptWhenEnabled() throws Exception {
        mockRestServiceServer.expect(requestTo(NVIDIA_CHAT_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.messages[0].role").value("system"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.messages[0].content").value(org.hamcrest.Matchers.containsString("web search capability")))
                .andRespond(withSuccess(
                        "{\"choices\":[{\"message\":{\"content\":\"Web search summary ready.\"}}]}",
                        MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/ai/chat")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "provider": "nvidia",
                                  "messages": [
                                    {"role": "user", "content": "Latest release notes?", "webSearch": true}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Web search summary ready."));

        mockRestServiceServer.verify();
    }

    @Test
    void generatesImageFromNvidiaEndpointAndReturnsBase64() throws Exception {
        mockRestServiceServer.expect(requestTo("https://ai.api.nvidia.com/v1/genai/black-forest-labs/flux.1-dev"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-nvidia-key"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.width").value(1344))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.height").value(768))
                .andRespond(withSuccess(
                        "{\"artifacts\":[{\"base64\":\"iVBORw0KGgoAAAANSUhEUgAAAAE=\"}]}",
                        MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/ai/image")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "provider": "nvidia",
                                  "prompt": "Warm oak desk at sunrise",
                                  "aspectRatio": "16:9"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("nvidia"))
                .andExpect(jsonPath("$.mimeType").value("image/png"))
                .andExpect(jsonPath("$.imageBase64").value("iVBORw0KGgoAAAANSUhEUgAAAAE="));

        mockRestServiceServer.verify();
    }

    @Test
    void rejectsInvalidConversationBeforeCallingTheProvider() throws Exception {
        mockMvc.perform(post("/api/v1/ai/chat")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "provider": "nvidia",
                                  "messages": [{"role": "assistant", "content": "Unexpected turn"}]
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockRestServiceServer.verify();
    }

    @Test
    void sendsAnthropicChatUsingItsNativeMessageContract() throws Exception {
        mockRestServiceServer.expect(requestTo("https://api.anthropic.com/v1/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-api-key", "test-anthropic-key"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.model").value("test-anthropic-model"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.messages[0].role").value("user"))
                .andRespond(withSuccess(
                        "{\"content\":[{\"type\":\"text\",\"text\":\"Claude response\"}]}",
                        MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/ai/chat")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "provider": "anthropic",
                                  "messages": [{"role": "user", "content": "Hello"}]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Claude response"));

        mockRestServiceServer.verify();
    }

    @Test
    void mapsAssistantTurnsToGeminiModelMessages() throws Exception {
        mockRestServiceServer.expect(requestTo(
                        "https://generativelanguage.googleapis.com/v1beta/models/test-gemini-model:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-gemini-key"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.contents[1].role").value("model"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers
                        .jsonPath("$.systemInstruction.parts[0].text").exists())
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Gemini response\"}]}}]}",
                        MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/ai/chat")
                        .with(TestOwnerRequest.authenticatedOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "provider": "gemini",
                                  "messages": [
                                    {"role": "user", "content": "Hello"},
                                    {"role": "assistant", "content": "Hi"},
                                    {"role": "user", "content": "Follow-up"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Gemini response"));

        mockRestServiceServer.verify();
    }
}
