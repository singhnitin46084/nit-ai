package com.nitai.service;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiProviderServiceTest {

    @Test
    void unconfiguredNvidiaProviderFailsWithoutCallingTheNetwork() {
        AiProviderService service = new AiProviderService(RestClient.builder());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.generateDraft("nvidia", "Write a short reply"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), exception.getStatusCode().value());
        assertTrue(exception.getReason().contains("NVIDIA_API_KEY"));
    }

    @Test
    void unconfiguredNvidiaChatFailsWithoutCallingTheNetwork() {
        AiProviderService service = new AiProviderService(RestClient.builder());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.chat("nvidia", List.of(new AiProviderService.ChatMessage("user", "Hello"))));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), exception.getStatusCode().value());
        assertTrue(exception.getReason().contains("NVIDIA_API_KEY"));
    }

    @Test
    void unknownProviderIsRejectedWithoutCallingTheNetwork() {
        AiProviderService service = new AiProviderService(RestClient.builder());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.generateDraft("not-a-provider", "Write a short reply"));

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
    }

    @Test
    void providerStatusReportsConfigurationWithoutReturningTheKey() {
        AiProviderService service = new AiProviderService(RestClient.builder());
        ReflectionTestUtils.setField(service, "nvidiaApiKey", "test-key-not-valid");

        AiProviderService.ProviderStatus status = service.getProviders().stream()
                .filter(provider -> provider.id().equals("nvidia"))
                .findFirst()
                .orElseThrow();

        assertTrue(status.configured());
        assertFalse(status.toString().contains("test-key-not-valid"));
    }
}
