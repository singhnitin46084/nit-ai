package com.nitai.api;

import java.time.LocalDateTime;

import com.nitai.entity.Message;

public record MessageResponse(
        Long id,
        String sender,
        String channel,
        String messageText,
        String draft,
        String status,
        LocalDateTime createdAt) {

    public static MessageResponse from(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getSender(),
                message.getChannel(),
                message.getMessageText(),
                message.getDraft(),
                message.getStatus(),
                message.getCreatedAt());
    }
}
