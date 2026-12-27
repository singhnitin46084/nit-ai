package com.nitai.controller;

import com.nitai.api.MessageResponse;
import com.nitai.api.UpdateMessageStatusRequest;
import com.nitai.entity.ActivityEventType;
import com.nitai.entity.ActivityOutcome;
import com.nitai.entity.Message;
import com.nitai.service.ActivityService;
import com.nitai.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/messages")
public class MessageStatusController {

    private final MessageService messageService;
    private final ActivityService activityService;

    public MessageStatusController(MessageService messageService, ActivityService activityService) {
        this.messageService = messageService;
        this.activityService = activityService;
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public ResponseEntity<MessageResponse> updateStatus(
            @PathVariable Long id,
            @Valid @ModelAttribute UpdateMessageStatusRequest request) {
        Message savedMessage = messageService.transitionReviewStatus(id, request.value());
        ActivityEventType eventType = switch (savedMessage.getStatus()) {
            case "APPROVED" -> ActivityEventType.MESSAGE_APPROVED;
            case "REJECTED" -> ActivityEventType.MESSAGE_REJECTED;
            default -> ActivityEventType.MESSAGE_APPROVAL_REVOKED;
        };
        activityService.record(
                id,
                eventType,
                ActivityOutcome.SUCCESS);
        return ResponseEntity.ok(MessageResponse.from(savedMessage));
    }
}