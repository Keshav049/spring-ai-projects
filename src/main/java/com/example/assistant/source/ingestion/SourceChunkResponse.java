package com.example.assistant.source.ingestion;

import java.time.Instant;
import java.util.UUID;

public record SourceChunkResponse(
        UUID id,
        UUID sourceId,
        UUID sourceVersionId,
        int sequence,
        String heading,
        Integer pageNumber,
        String text,
        int characterCount,
        Integer tokenCount,
        Instant createdAt
) {
    static SourceChunkResponse from(SourceChunkEntity chunk) {
        return new SourceChunkResponse(
                chunk.getId(),
                chunk.getSourceDocumentId(),
                chunk.getSourceVersionId(),
                chunk.getChunkSequence(),
                chunk.getHeading(),
                chunk.getPageNumber(),
                chunk.getTextContent(),
                chunk.getCharacterCount(),
                chunk.getTokenCount(),
                chunk.getCreatedAt()
        );
    }
}
