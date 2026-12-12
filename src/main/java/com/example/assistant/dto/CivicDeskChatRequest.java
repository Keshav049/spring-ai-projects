package com.example.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CivicDeskChatRequest(
        @NotBlank @Size(max = 8000) String question,
        @Pattern(regexp = "(?i)en|hi|mr|auto", message = "language must be en, hi, mr, or auto")
        String language
) {
}
