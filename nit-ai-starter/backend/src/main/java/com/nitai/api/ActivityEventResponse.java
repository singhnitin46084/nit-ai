package com.nitai.api;

import java.time.LocalDateTime;

import com.nitai.entity.ActivityEvent;
import com.nitai.entity.ActivityOutcome;

public record ActivityEventResponse(
        Long id,
        Long messageId,
        String eventType,
        ActivityOutcome outcome,
        String correlationId,
        LocalDateTime createdAt) {

    public static ActivityEventResponse from(ActivityEvent event) {
        return new ActivityEventResponse(
                event.getId(),
                event.getMessageId(),
                event.getEventType().name(),
                event.getOutcome(),
                event.getCorrelationId(),
                event.getCreatedAt());
    }
}
