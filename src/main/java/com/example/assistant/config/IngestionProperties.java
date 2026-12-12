package com.example.assistant.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.ingestion")
public record IngestionProperties(
        @DefaultValue("10MB") @NotNull DataSize maxFileSize,
        @DefaultValue("1000000") @Min(1) @Max(1000000) int maxDocumentCharacters,
        @DefaultValue("1200") @Min(100) @Max(10000) int chunkSize,
        @DefaultValue("150") @Min(0) @Max(9900) int chunkOverlap,
        @DefaultValue("500") @Min(1) @Max(5000) int maxPdfPages
) {
    public IngestionProperties {
        if (chunkOverlap >= chunkSize) {
            throw new IllegalArgumentException("chunk-overlap must be smaller than chunk-size");
        }
    }
}
