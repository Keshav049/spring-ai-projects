package com.example.assistant.source.ingestion;

import com.example.assistant.source.api.SourceVersionResponse;

import java.util.UUID;

public record SourceIngestionResponse(
        UUID sourceId,
        SourceVersionResponse version,
        String format,
        String inputChecksum,
        int chunkCount
) {
}
