package com.example.assistant.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CivicDeskFeedbackRequest(
        @NotNull UUID requestId,
        @NotNull CivicDeskFeedbackType type,
        @Size(max = 500) String explanation
) {
}
