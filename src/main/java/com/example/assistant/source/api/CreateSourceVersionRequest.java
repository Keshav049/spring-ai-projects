package com.example.assistant.source.api;

import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateSourceVersionRequest(
        @jakarta.validation.constraints.NotBlank
        @Size(max = 1_000_000, message = "content must not exceed 1000000 characters")
        String content,
        @PastOrPresent LocalDate publicationDate
) {
}
