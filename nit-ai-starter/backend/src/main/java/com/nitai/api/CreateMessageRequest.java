package com.nitai.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateMessageRequest(
        @NotBlank @Size(max = 100) String sender,
        @NotBlank @Size(max = 50) String channel,
        @NotBlank @Size(max = 10_000) String messageText) {
}
