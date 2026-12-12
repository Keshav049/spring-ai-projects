package com.example.assistant.source.retrieval;

import java.util.UUID;

public record SourceChunkSearchResult(
        UUID chunkId,
        UUID sourceId,
        UUID sourceVersionId,
        int versionNumber,
        String title,
        String officialUrl,
        String jurisdiction,
        String category,
        int sequence,
        String heading,
        Integer pageNumber,
        String text,
        int characterCount,
        double relevance
) {
}
