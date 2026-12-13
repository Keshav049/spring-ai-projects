package com.example.assistant.dto;

import java.time.Instant;
import java.util.UUID;

public record CivicDeskFeedbackResponse(
        UUID feedbackId,
        UUID requestId,
        CivicDeskFeedbackType type,
        Instant createdAt
) {
}
