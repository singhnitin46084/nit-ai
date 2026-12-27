
package com.nitai.service;

import com.nitai.entity.Message;
import com.nitai.repository.MessageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class MessageService {

    private static final String PENDING = "PENDING";
    private static final String APPROVED = "APPROVED";
    private static final String REJECTED = "REJECTED";

    private final MessageRepository messageRepository;

    public MessageService(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    public List<Message> getAllMessages() {
        return messageRepository.findAll();
    }

    public Message saveMessage(Message message) {
        return messageRepository.save(message);
    }

    public Message getMessageById(Long id) {
        return messageRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
    }

    @Transactional
    public Message transitionReviewStatus(Long id, String requestedStatus) {
        Message message = messageRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
        String currentStatus = message.getStatus();

        boolean allowed = switch (currentStatus) {
            case PENDING -> (APPROVED.equals(requestedStatus) && hasDraft(message))
                    || REJECTED.equals(requestedStatus);
            case APPROVED -> PENDING.equals(requestedStatus);
            case REJECTED -> false;
            default -> false;
        };
        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The requested review-state transition is not allowed");
        }

        message.setStatus(requestedStatus);
        return messageRepository.save(message);
    }

    @Transactional
    public Message prepareForDraftGeneration(Long id) {
        Message message = messageRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
        if (REJECTED.equals(message.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Rejected messages cannot be redrafted");
        }
        if (APPROVED.equals(message.getStatus())) {
            message.setStatus(PENDING);
            return messageRepository.save(message);
        }
        if (!PENDING.equals(message.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Message is not available for draft generation");
        }
        return message;
    }

    public void deleteMessage(Long id) {
        messageRepository.deleteById(id);
    }

    private boolean hasDraft(Message message) {
        return message.getDraft() != null && !message.getDraft().isBlank();
    }
}
