package com.example.assistant.dto;

import java.util.List;

public record CivicDeskChatResponse(
        String answer,
        String language,
        CivicDeskAnswerStatus status,
        List<CivicDeskCitation> citations,
        String insufficientEvidenceExplanation,
        String requestId,
        CivicDeskTokenUsage tokenUsage,
        Long providerLatencyMillis,
        String evidenceValidationNote,
        String detectedLanguage,
        String requestedLanguage,
        String answerLanguage
) {
}
