package com.nitai.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ChannelIntegrationServiceTest {

    private final ChannelIntegrationService service = new ChannelIntegrationService(RestClient.builder());

    @Test
    void acceptsInternationalPhoneNumberLengthBoundaries() {
        assertDoesNotThrow(() -> ChannelIntegrationService.validatePhoneNumber("+12345678"));
        assertDoesNotThrow(() -> ChannelIntegrationService.validatePhoneNumber("+123456789012345"));
    }

    @Test
    void rejectsMalformedAndOutOfRangePhoneNumbers() {
        for (String phoneNumber : new String[]{
                null, "14155552671", "+1234567", "+01234567", "+1234567890123456", "+1 4155552671"
        }) {
            ResponseStatusException exception = assertThrows(
                    ResponseStatusException.class,
                    () -> ChannelIntegrationService.validatePhoneNumber(phoneNumber));
            assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        }
    }

    @Test
    void missingChannelCredentialsFailBeforeAnyRequest() {
        ResponseStatusException whatsappException = assertThrows(
                ResponseStatusException.class,
                () -> service.sendWhatsApp("+14155552671", "A test draft"));
        ResponseStatusException voiceException = assertThrows(
                ResponseStatusException.class,
                () -> service.placeCall("+14155552671", "A test draft"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), whatsappException.getStatusCode().value());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE.value(), voiceException.getStatusCode().value());
        assertFalse(service.getStatus().whatsappConfigured());
        assertFalse(service.getStatus().voiceConfigured());
    }
}
