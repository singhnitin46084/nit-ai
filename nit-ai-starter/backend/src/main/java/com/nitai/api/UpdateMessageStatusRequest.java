package com.nitai.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record UpdateMessageStatusRequest(
        @NotBlank @Pattern(regexp = "PENDING|APPROVED|REJECTED") String value) {
}
