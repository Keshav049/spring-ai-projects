package com.example.assistant.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.embedding")
public record EmbeddingProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("text-multilingual-embedding-002") @NotBlank String modelIdentifier,
        @DefaultValue("768") @Min(1) @Max(768) int dimensions,
        @DefaultValue("5") @Min(1) @Max(20) int defaultTopK,
        @DefaultValue("0.35") @DecimalMin("-1.0") @DecimalMax("1.0") double minimumSimilarity,
        @DefaultValue("10000") @Min(100) @Max(120000) int providerTimeoutMillis
) {

    public static final int VECTOR_DIMENSIONS = 768;

    public EmbeddingProperties {
        if (dimensions != VECTOR_DIMENSIONS) {
            throw new IllegalArgumentException(
                    "The configured embedding dimensions must match the pgvector schema (768)"
            );
        }
    }
}
