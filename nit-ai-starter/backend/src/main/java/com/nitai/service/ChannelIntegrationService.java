package com.nitai.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatusCode;
import tools.jackson.databind.JsonNode;

import java.util.Map;

@Service
@SuppressWarnings("deprecation")
public class ChannelIntegrationService {

    private final RestClient restClient;

    public ChannelIntegrationService(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    @Value("${channels.whatsapp.access-token:}")
    private String whatsappAccessToken;
    @Value("${channels.whatsapp.phone-number-id:}")
    private String whatsappPhoneNumberId;
    @Value("${channels.whatsapp.graph-version:v22.0}")
    private String whatsappGraphVersion;
    @Value("${channels.twilio.account-sid:}")
    private String twilioAccountSid;
    @Value("${channels.twilio.auth-token:}")
    private String twilioAuthToken;
    @Value("${channels.twilio.from-number:}")
    private String twilioFromNumber;

    public Map<String, String> sendWhatsApp(String phoneNumber, String text) {
        requireConfigured(whatsappAccessToken, "META_WHATSAPP_ACCESS_TOKEN");
        requireConfigured(whatsappPhoneNumberId, "META_WHATSAPP_PHONE_NUMBER_ID");
        validatePhoneNumber(phoneNumber);

        JsonNode response = execute("Meta WhatsApp", restClient.post()
                .uri("https://graph.facebook.com/{version}/{phoneNumberId}/messages",
                        whatsappGraphVersion, whatsappPhoneNumberId)
                .headers(headers -> headers.setBearerAuth(whatsappAccessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "messaging_product", "whatsapp",
                        "to", phoneNumber.replace("+", ""),
                        "type", "text",
                        "text", Map.of("body", text))));
        String messageId = response == null ? null : response.path("messages").path(0).path("id").asText();
        if (messageId == null || messageId.isBlank()) {
            throw new ChannelDispatchException(
                    HttpStatus.BAD_GATEWAY, "Meta WhatsApp API returned no message ID", true,
                    "UPSTREAM_RESPONSE_UNKNOWN");
        }
        return Map.of("provider", "WhatsApp", "messageId", messageId);
    }

    public Map<String, String> placeCall(String phoneNumber, String text) {
        requireConfigured(twilioAccountSid, "TWILIO_ACCOUNT_SID");
        requireConfigured(twilioAuthToken, "TWILIO_AUTH_TOKEN");
        requireConfigured(twilioFromNumber, "TWILIO_FROM_NUMBER");
        validatePhoneNumber(phoneNumber);

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", phoneNumber);
        form.add("From", twilioFromNumber);
        form.add("Twiml", "<Response><Say>" + escapeXml(text) + "</Say></Response>");
        JsonNode response = execute("Twilio Voice", restClient.post()
                .uri("https://api.twilio.com/2010-04-01/Accounts/{accountSid}/Calls.json", twilioAccountSid)
                .headers(headers -> headers.setBasicAuth(twilioAccountSid, twilioAuthToken))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form));
        String callId = response == null ? null : response.path("sid").asText();
        if (callId == null || callId.isBlank()) {
            throw new ChannelDispatchException(
                    HttpStatus.BAD_GATEWAY, "Twilio returned no call ID", true, "UPSTREAM_RESPONSE_UNKNOWN");
        }
        return Map.of("provider", "Twilio Voice", "callId", callId);
    }

    public ChannelStatus getStatus() {
        return new ChannelStatus(
                configured(whatsappAccessToken) && configured(whatsappPhoneNumberId),
                configured(twilioAccountSid) && configured(twilioAuthToken) && configured(twilioFromNumber));
    }

    public static void validatePhoneNumber(String phoneNumber) {
        if (phoneNumber == null || !phoneNumber.matches("\\+[1-9]\\d{7,14}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Enter a recipient phone number in international format, for example +14155552671");
        }
    }

    private JsonNode execute(String channel, RestClient.RequestBodySpec request) {
        try {
            return request.retrieve().body(JsonNode.class);
        } catch (RestClientResponseException exception) {
            boolean ambiguous = exception.getStatusCode().is5xxServerError();
            throw new ChannelDispatchException(
                    HttpStatus.BAD_GATEWAY,
                    channel + " request failed (upstream HTTP " + exception.getStatusCode().value() + ")",
                    ambiguous,
                    ambiguous ? "UPSTREAM_RESPONSE_UNKNOWN" : "UPSTREAM_REJECTED");
        } catch (ResourceAccessException exception) {
            throw new ChannelDispatchException(
                    HttpStatus.SERVICE_UNAVAILABLE, channel + " API is unreachable", true, "UPSTREAM_TIMEOUT");
        }
    }

    private void requireConfigured(String value, String environmentVariable) {
        if (!configured(value)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Configure " + environmentVariable + " before using this channel");
        }
    }

    private boolean configured(String value) {
        return value != null && !value.isBlank();
    }

    private String escapeXml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public record ChannelStatus(boolean whatsappConfigured, boolean voiceConfigured) {
    }

    public static class ChannelDispatchException extends ResponseStatusException {

        private final boolean ambiguous;
        private final String failureCode;

        public ChannelDispatchException(
                HttpStatusCode status, String reason, boolean ambiguous, String failureCode) {
            super(status, reason);
            this.ambiguous = ambiguous;
            this.failureCode = failureCode;
        }

        public boolean isAmbiguous() {
            return ambiguous;
        }

        public String getFailureCode() {
            return failureCode;
        }
    }
}
