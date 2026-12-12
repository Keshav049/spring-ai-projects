package com.example.assistant.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Objects;

public record ChatMessagesRequest(
        @NotEmpty(message = "messages must contain a system message and at least one user message")
        @Size(max = 20, message = "messages must not contain more than 20 entries")
        List<@NotNull(message = "messages must not contain null entries") @Valid ChatMessage> messages
) {

    @AssertTrue(message = "messages must contain exactly one system message and at least one user message")
    public boolean hasValidMessageRoles() {
        if (messages == null || messages.isEmpty() || messages.stream().anyMatch(Objects::isNull)) {
            return false;
        }

        long systemMessages = messages.stream()
                .filter(message -> "system".equals(message.role()))
                .count();
        long userMessages = messages.stream()
                .filter(message -> "user".equals(message.role()))
                .count();
        return "system".equals(messages.getFirst().role())
                && systemMessages == 1
                && userMessages >= 1;
    }

    public record ChatMessage(
            @NotBlank(message = "role is required")
            @Pattern(regexp = "system|user", message = "role must be system or user")
            String role,
            @NotBlank(message = "message is required")
            @Size(max = 8000, message = "message must not exceed 8000 characters")
            String message
    ) {
    }
}
