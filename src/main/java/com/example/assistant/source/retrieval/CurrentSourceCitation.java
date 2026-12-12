package com.example.assistant.source.retrieval;

import java.time.LocalDate;
import java.util.UUID;

public record CurrentSourceCitation(
        UUID chunkId,
        UUID sourceId,
        UUID sourceVersionId,
        String title,
        String issuingOrganization,
        String officialUrl,
        String heading,
        Integer pageNumber,
        LocalDate publicationDate,
        LocalDate lastReviewedDate
) {
}
