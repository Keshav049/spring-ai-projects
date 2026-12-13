package com.example.assistant.source.ingestion;

import java.time.Instant;
import java.util.UUID;

public record AdminIngestionAttemptResponse(
        UUID id,
        UUID sourceVersionId,
        IngestionAttemptStatus status,
        String errorCode,
        Instant createdAt
) {
    public static AdminIngestionAttemptResponse from(SourceIngestionAttemptEntity attempt) {
        return new AdminIngestionAttemptResponse(
                attempt.getId(),
                attempt.getSourceVersionId(),
                attempt.getStatus(),
                attempt.getErrorCode(),
                attempt.getCreatedAt()
        );
    }
}
