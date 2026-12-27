package com.nitai.service;

import java.util.Optional;

import com.nitai.entity.Message;
import com.nitai.entity.OutboundAction;
import com.nitai.repository.MessageRepository;
import com.nitai.repository.OutboundActionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OutboundActionReservationService {

    private final MessageRepository messageRepository;
    private final OutboundActionRepository outboundActionRepository;

    public OutboundActionReservationService(
            MessageRepository messageRepository,
            OutboundActionRepository outboundActionRepository) {
        this.messageRepository = messageRepository;
        this.outboundActionRepository = outboundActionRepository;
    }

    @Transactional
    public Reservation reserve(Long messageId, String channel, String owner, String idempotencyKey) {
        Optional<OutboundAction> prior = outboundActionRepository
                .findByRequestingOwnerAndChannelAndIdempotencyKey(owner, channel, idempotencyKey);
        if (prior.isPresent()) {
            return existing(prior.get(), messageId, channel);
        }

        Message message = messageRepository.findByIdForUpdate(messageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
        if (!"APPROVED".equals(message.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Approve this message before sending it or placing a call");
        }
        if (message.getDraft() == null || message.getDraft().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Generate a draft before sending it or placing a call");
        }

        prior = outboundActionRepository
                .findByRequestingOwnerAndChannelAndIdempotencyKey(owner, channel, idempotencyKey);
        if (prior.isPresent()) {
            return existing(prior.get(), messageId, channel);
        }

        OutboundAction action = outboundActionRepository.saveAndFlush(
                new OutboundAction(messageId, channel, owner, idempotencyKey));
        return new Reservation(action, true, message.getDraft());
    }

    private Reservation existing(OutboundAction action, Long messageId, String channel) {
        if (!action.getMessageId().equals(messageId) || !action.getChannel().equals(channel)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This idempotency key is already associated with a different action");
        }
        return new Reservation(action, false, null);
    }

    public record Reservation(OutboundAction action, boolean created, String draft) {
    }
}
