package com.example.assistant.source.api;

import java.util.UUID;

public record EmbeddingRetryResponse(
        UUID sourceId,
        UUID sourceVersionId,
        int regeneratedChunkCount
) {
}
