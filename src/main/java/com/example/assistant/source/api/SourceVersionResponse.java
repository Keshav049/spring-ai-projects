package com.example.assistant.source.api;

import com.example.assistant.source.domain.SourceVersionStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SourceVersionResponse(
        UUID id,
        UUID sourceId,
        int versionNumber,
        String contentChecksum,
        LocalDate publicationDate,
        LocalDate reviewDate,
        SourceVersionStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
