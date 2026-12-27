package com.nitai.controller;

import com.nitai.api.OutboundActionResponse;
import com.nitai.api.ReconcileOutboundActionRequest;
import com.nitai.service.ChannelIntegrationService;
import com.nitai.service.ChannelIntegrationService.ChannelStatus;
import com.nitai.service.OutboundActionService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ChannelIntegrationController {

    private final ChannelIntegrationService channelIntegrationService;
    private final OutboundActionService outboundActionService;

    public ChannelIntegrationController(
            ChannelIntegrationService channelIntegrationService,
            OutboundActionService outboundActionService) {
        this.channelIntegrationService = channelIntegrationService;
        this.outboundActionService = outboundActionService;
    }

    @GetMapping("/channels/status")
    public ChannelStatus getChannelStatus() {
        return channelIntegrationService.getStatus();
    }

    @PostMapping("/messages/{id}/whatsapp")
    public ResponseEntity<OutboundActionResponse> sendWhatsApp(
            @PathVariable Long id,
            @Valid @RequestBody PhoneNumberRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @AuthenticationPrincipal Jwt jwt) {
        OutboundActionService.DispatchResult result = outboundActionService.dispatch(
                id, "WHATSAPP", owner(jwt), idempotencyKey, request.phoneNumber());
        return ResponseEntity.status(result.status()).body(result.body());
    }

    @PostMapping("/messages/{id}/call")
    public ResponseEntity<OutboundActionResponse> placeCall(
            @PathVariable Long id,
            @Valid @RequestBody PhoneNumberRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @AuthenticationPrincipal Jwt jwt) {
        OutboundActionService.DispatchResult result = outboundActionService.dispatch(
                id, "VOICE", owner(jwt), idempotencyKey, request.phoneNumber());
        return ResponseEntity.status(result.status()).body(result.body());
    }

    @GetMapping("/outbound-actions/{id}")
    public OutboundActionResponse getOutboundAction(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return outboundActionService.get(id, owner(jwt));
    }

    @GetMapping("/outbound-actions/unresolved")
    public List<OutboundActionResponse> getUnresolvedOutboundActions(
            @AuthenticationPrincipal Jwt jwt) {
        return outboundActionService.getUnresolved(owner(jwt));
    }

    @PatchMapping("/outbound-actions/{id}/reconciliation")
    public OutboundActionResponse reconcileOutboundAction(
            @PathVariable Long id,
            @Valid @RequestBody ReconcileOutboundActionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return outboundActionService.reconcile(id, owner(jwt), request);
    }

    private String owner(Jwt jwt) {
        return jwt == null ? "local" : jwt.getSubject();
    }

    public record PhoneNumberRequest(String phoneNumber) {
    }
}
