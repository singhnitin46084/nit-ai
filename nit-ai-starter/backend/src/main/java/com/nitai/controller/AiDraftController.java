package com.nitai.controller;

import com.nitai.api.MessageResponse;
import com.nitai.entity.ActivityEventType;
import com.nitai.entity.ActivityOutcome;
import com.nitai.entity.Message;
import com.nitai.service.ActivityService;
import com.nitai.service.AiProviderService;
import com.nitai.service.MessageService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/messages")
public class AiDraftController {

    private final MessageService messageService;
    private final AiProviderService aiProviderService;
    private final ActivityService activityService;

    public AiDraftController(
            MessageService messageService,
            AiProviderService aiProviderService,
            ActivityService activityService) {
        this.messageService = messageService;
        this.aiProviderService = aiProviderService;
        this.activityService = activityService;
    }

    @PostMapping("/{id}/draft")
    public MessageResponse draft(@PathVariable Long id, @RequestParam(defaultValue = "gemini") String provider) {
        Message message = messageService.prepareForDraftGeneration(id);
        String prompt = "Write a short polite reply in the customer's language. "
                + "Do not invent fees, dates or facts. Customer message: " + message.getMessageText();
        try {
            message.setDraft(aiProviderService.generateDraft(provider, prompt));
        } catch (ResponseStatusException exception) {
            activityService.record(id, ActivityEventType.DRAFT_FAILED, ActivityOutcome.FAILURE);
            throw exception;
        }
        Message savedMessage = messageService.saveMessage(message);
        activityService.record(id, ActivityEventType.DRAFT_GENERATED, ActivityOutcome.SUCCESS);
        return MessageResponse.from(savedMessage);
    }
}
