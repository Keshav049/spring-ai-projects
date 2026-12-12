package com.example.assistant.source.api;

import com.example.assistant.source.domain.SourceStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SourceResponse(
        UUID id,
        String title,
        String description,
        String issuingOrganization,
        String officialUrl,
        String jurisdiction,
        String category,
        LocalDate publicationDate,
        UUID currentVersionId,
        Integer currentVersionNumber,
        LocalDate lastReviewedDate,
        SourceStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
