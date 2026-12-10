package com.example.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateDocumentRequest(
        @NotBlank(message = "title is required")
        @Size(max = 200, message = "title must not exceed 200 characters")
        String title,

        @NotBlank(message = "content is required")
        @Size(max = 30000, message = "content must not exceed 30000 characters")
        String content
) {
}
