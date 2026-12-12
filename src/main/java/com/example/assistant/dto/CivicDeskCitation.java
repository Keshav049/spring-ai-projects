package com.example.assistant.dto;

import java.time.LocalDate;
import java.util.UUID;

public record CivicDeskCitation(
        UUID chunkId,
        UUID sourceId,
        UUID sourceVersionId,
        String documentTitle,
        String issuingOrganization,
        String officialUrl,
        String sectionHeading,
        Integer pageNumber,
        LocalDate publicationDate,
        LocalDate lastReviewedDate
) {
}
