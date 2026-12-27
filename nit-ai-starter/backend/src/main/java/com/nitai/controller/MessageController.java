
package com.nitai.controller;

import java.time.LocalDateTime;
import java.util.List;

import com.nitai.api.CreateMessageRequest;
import com.nitai.api.MessageResponse;
import com.nitai.entity.Message;
import com.nitai.entity.ActivityEventType;
import com.nitai.entity.ActivityOutcome;
import com.nitai.service.ActivityService;
import com.nitai.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/messages")
public class MessageController {

    private final MessageService messageService;
    private final ActivityService activityService;

    public MessageController(MessageService messageService, ActivityService activityService) {
        this.messageService = messageService;
        this.activityService = activityService;
    }

    @GetMapping
    public List<MessageResponse> getAllMessages() {
        return messageService.getAllMessages().stream()
                .map(MessageResponse::from)
                .toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<MessageResponse> createMessage(@Valid @RequestBody CreateMessageRequest request) {
        Message message = new Message();
        message.setSender(request.sender().strip());
        message.setChannel(request.channel().strip());
        message.setMessageText(request.messageText());
        message.setStatus("PENDING");
        message.setCreatedAt(LocalDateTime.now());
        Message savedMessage = messageService.saveMessage(message);
        activityService.record(savedMessage.getId(), ActivityEventType.MESSAGE_CREATED, ActivityOutcome.SUCCESS);
        return ResponseEntity.status(HttpStatus.CREATED).body(MessageResponse.from(savedMessage));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MessageResponse> getMessageById(@PathVariable Long id) {
        return ResponseEntity.ok(MessageResponse.from(messageService.getMessageById(id)));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteMessage(@PathVariable Long id) {
        Message message = messageService.getMessageById(id);
        messageService.deleteMessage(id);
        activityService.record(message.getId(), ActivityEventType.MESSAGE_DELETED, ActivityOutcome.SUCCESS);
        return ResponseEntity.noContent().build();
    }
}
