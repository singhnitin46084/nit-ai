package com.nitai.service;

import java.time.LocalDateTime;
import java.time.Duration;

import com.nitai.entity.OutboundAction;
import com.nitai.entity.OutboundActionState;
import com.nitai.repository.OutboundActionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OutboundActionCompletionService {

    private final OutboundActionRepository outboundActionRepository;
    private static final Duration STALE_DISPATCH_AGE = Duration.ofMinutes(2);

    public OutboundActionCompletionService(OutboundActionRepository outboundActionRepository) {
        this.outboundActionRepository = outboundActionRepository;
    }

    @Transactional
    public OutboundAction complete(
            Long actionId,
            String owner,
            OutboundActionState state,
            String providerReference,
            String failureCode) {
        OutboundAction action = outboundActionRepository.findByIdAndRequestingOwnerForUpdate(actionId, owner)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Outbound action not found"));
        if (action.getState() == OutboundActionState.DISPATCHING) {
            action.setState(state);
            action.setProviderReference(redact(providerReference));
            action.setFailureCode(failureCode);
            return outboundActionRepository.save(action);
        }
        return action;
    }

    @Transactional
    public OutboundAction reconcile(
            Long actionId, String owner, OutboundActionState outcome, String providerReference) {
        OutboundAction action = outboundActionRepository.findByIdAndRequestingOwnerForUpdate(actionId, owner)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Outbound action not found"));
        if (action.getState() != OutboundActionState.DISPATCHING
                && action.getState() != OutboundActionState.UNKNOWN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only a dispatching or unknown action can be reconciled");
        }
        if (action.getState() == OutboundActionState.DISPATCHING
                && action.getUpdatedAt().isAfter(LocalDateTime.now().minus(STALE_DISPATCH_AGE))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Wait for the provider request to finish before reconciling this action");
        }
        action.setState(outcome);
        action.setProviderReference(redact(providerReference));
        action.setFailureCode(null);
        action.setReconciledAt(LocalDateTime.now());
        return outboundActionRepository.save(action);
    }

    public static String redact(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.strip();
        return "***" + trimmed.substring(Math.max(0, trimmed.length() - 6));
    }
}
