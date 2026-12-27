package com.nitai.service;

import java.util.Map;
import java.util.Optional;
import java.util.List;
import java.util.Set;

import com.nitai.api.OutboundActionResponse;
import com.nitai.api.ReconcileOutboundActionRequest;
import com.nitai.entity.ActivityEventType;
import com.nitai.entity.ActivityOutcome;
import com.nitai.entity.OutboundAction;
import com.nitai.entity.OutboundActionState;
import com.nitai.error.OutboundActionException;
import com.nitai.repository.OutboundActionRepository;
import com.nitai.service.ChannelIntegrationService.ChannelDispatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OutboundActionService {

    private final OutboundActionRepository outboundActionRepository;
    private final OutboundActionReservationService reservationService;
    private final OutboundActionCompletionService completionService;
    private final ChannelIntegrationService channelIntegrationService;
    private final ActivityService activityService;

    public OutboundActionService(
            OutboundActionRepository outboundActionRepository,
            OutboundActionReservationService reservationService,
            OutboundActionCompletionService completionService,
            ChannelIntegrationService channelIntegrationService,
            ActivityService activityService) {
        this.outboundActionRepository = outboundActionRepository;
        this.reservationService = reservationService;
        this.completionService = completionService;
        this.channelIntegrationService = channelIntegrationService;
        this.activityService = activityService;
    }

    public DispatchResult dispatch(
            Long messageId,
            String channel,
            String owner,
            String idempotencyKey,
            String phoneNumber) {
        validateIdempotencyKey(idempotencyKey);
        ChannelIntegrationService.validatePhoneNumber(phoneNumber);

        Optional<OutboundAction> existing = outboundActionRepository
                .findByRequestingOwnerAndChannelAndIdempotencyKey(owner, channel, idempotencyKey);
        if (existing.isPresent()) {
            return existingResult(existing.get(), messageId, channel);
        }

        OutboundActionReservationService.Reservation reservation;
        try {
            reservation = reservationService.reserve(messageId, channel, owner, idempotencyKey);
        } catch (DataIntegrityViolationException exception) {
            OutboundAction action = outboundActionRepository
                    .findByRequestingOwnerAndChannelAndIdempotencyKey(owner, channel, idempotencyKey)
                    .orElseThrow(() -> exception);
            return existingResult(action, messageId, channel);
        }
        if (!reservation.created()) {
            return existingResult(reservation.action(), messageId, channel);
        }

        OutboundAction intent = reservation.action();
        ActivityEventType successEvent = "WHATSAPP".equals(channel)
                ? ActivityEventType.WHATSAPP_SENT
                : ActivityEventType.VOICE_CALL_STARTED;
        ActivityEventType failureEvent = "WHATSAPP".equals(channel)
                ? ActivityEventType.WHATSAPP_FAILED
                : ActivityEventType.VOICE_CALL_FAILED;
        String providerReference;
        try {
            Map<String, String> providerResult = "WHATSAPP".equals(channel)
                    ? channelIntegrationService.sendWhatsApp(phoneNumber, reservation.draft())
                    : channelIntegrationService.placeCall(phoneNumber, reservation.draft());
            providerReference = providerResult.get("messageId");
            if (providerReference == null) {
                providerReference = providerResult.get("callId");
            }
        } catch (ChannelDispatchException exception) {
            OutboundActionState finalState = exception.isAmbiguous()
                    ? OutboundActionState.UNKNOWN
                    : OutboundActionState.FAILED;
            OutboundAction completed = completionService.complete(
                    intent.getId(), owner, finalState, null, exception.getFailureCode());
            activityService.record(intent.getMessageId(), failureEvent, ActivityOutcome.FAILURE);
            HttpStatusCode status = exception.isAmbiguous()
                    ? HttpStatus.SERVICE_UNAVAILABLE
                    : HttpStatus.BAD_GATEWAY;
            String code = exception.isAmbiguous() ? "OUTBOUND_ACTION_UNKNOWN" : "OUTBOUND_ACTION_FAILED";
            String detail = exception.isAmbiguous()
                    ? "The provider outcome is unknown. Do not retry with a new key; reconcile this action first."
                    : "The provider rejected this action. Review the failure before starting a new attempt.";
            throw new OutboundActionException(
                    status, code, detail, completed.getId(), completed.getState().name());
        } catch (ResponseStatusException exception) {
            OutboundAction completed = completionService.complete(
                    intent.getId(), owner, OutboundActionState.FAILED, null, "CHANNEL_UNAVAILABLE");
            activityService.record(intent.getMessageId(), failureEvent, ActivityOutcome.FAILURE);
            throw new OutboundActionException(
                    exception.getStatusCode(), "OUTBOUND_ACTION_FAILED",
                    "The channel could not accept this action. Review the configuration before trying again.",
                    completed.getId(), completed.getState().name());
        } catch (RuntimeException exception) {
            OutboundAction completed = completionService.complete(
                    intent.getId(), owner, OutboundActionState.UNKNOWN, null, "UNEXPECTED_PROVIDER_FAILURE");
            activityService.record(intent.getMessageId(), failureEvent, ActivityOutcome.FAILURE);
            throw new OutboundActionException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "OUTBOUND_ACTION_UNKNOWN",
                    "The provider outcome is unknown. Do not retry with a new key; reconcile this action first.",
                    completed.getId(),
                    completed.getState().name());
        }

        OutboundAction completed = completionService.complete(
                intent.getId(), owner, OutboundActionState.SUCCEEDED, providerReference, null);
        activityService.record(intent.getMessageId(), successEvent, ActivityOutcome.SUCCESS);
        return new DispatchResult(HttpStatus.OK, OutboundActionResponse.from(completed));
    }

    public OutboundActionResponse get(Long actionId, String owner) {
        return outboundActionRepository.findByIdAndRequestingOwner(actionId, owner)
                .map(OutboundActionResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Outbound action not found"));
    }

    public List<OutboundActionResponse> getUnresolved(String owner) {
        return outboundActionRepository
                .findTop100ByRequestingOwnerAndStateInOrderByCreatedAtDesc(
                        owner, Set.of(OutboundActionState.DISPATCHING, OutboundActionState.UNKNOWN))
                .stream()
                .map(OutboundActionResponse::from)
                .toList();
    }

    public OutboundActionResponse reconcile(
            Long actionId, String owner, ReconcileOutboundActionRequest request) {
        OutboundActionState outcome = OutboundActionState.valueOf(request.outcome());
        OutboundAction reconciled = completionService.reconcile(
                actionId, owner, outcome, request.providerReference());
        return OutboundActionResponse.from(reconciled);
    }

    private DispatchResult existingResult(OutboundAction action, Long messageId, String channel) {
        if (!action.getMessageId().equals(messageId) || !action.getChannel().equals(channel)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This idempotency key is already associated with a different action");
        }
        if (action.getState() == OutboundActionState.FAILED) {
            throw new OutboundActionException(
                    HttpStatus.CONFLICT,
                    "OUTBOUND_ACTION_FAILED",
                    "This idempotency key already has a definite failure. Review the action before starting a new attempt.",
                    action.getId(),
                    action.getState().name());
        }
        HttpStatus status = action.getState() == OutboundActionState.SUCCEEDED
                ? HttpStatus.OK
                : HttpStatus.ACCEPTED;
        return new DispatchResult(status, OutboundActionResponse.from(action));
    }

    private void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || !idempotencyKey.matches("[A-Za-z0-9._:-]{16,128}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must contain 16 to 128 safe characters");
        }
    }

    public record DispatchResult(HttpStatus status, OutboundActionResponse body) {
    }
}
