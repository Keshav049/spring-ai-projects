package com.example.assistant.source.api;

import com.example.assistant.source.domain.SourceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangeSourceStatusRequest(
        @NotNull SourceStatus status,
        @NotBlank @Size(max = 64)
        @Pattern(regexp = "[A-Z][A-Z0-9_]*", message = "reasonCode must be an uppercase code")
        String reasonCode
) {
}
