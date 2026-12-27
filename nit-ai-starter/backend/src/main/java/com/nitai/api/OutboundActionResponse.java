package com.nitai.api;

import java.time.LocalDateTime;

import com.nitai.entity.OutboundAction;

public record OutboundActionResponse(
        Long actionId,
        Long messageId,
        String channel,
        String state,
        String providerReference,
        String failureCode,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime reconciledAt) {

    public static OutboundActionResponse from(OutboundAction action) {
        return new OutboundActionResponse(
                action.getId(),
                action.getMessageId(),
                action.getChannel(),
                action.getState().name(),
                action.getProviderReference(),
                action.getFailureCode(),
                action.getCreatedAt(),
                action.getUpdatedAt(),
                action.getReconciledAt());
    }
}
