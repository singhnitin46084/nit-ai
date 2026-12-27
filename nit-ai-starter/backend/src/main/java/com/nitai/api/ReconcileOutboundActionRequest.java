package com.nitai.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ReconcileOutboundActionRequest(
        @NotNull
        @Pattern(regexp = "SUCCEEDED|FAILED")
        String outcome,
        @Size(max = 255)
        String providerReference) {
}
