package com.example.assistant.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.rag")
public record RagProperties(
        @DefaultValue("4") @Min(1) @Max(20) int maxResults,
        @DefaultValue("0.3") @DecimalMin("0.0") @DecimalMax("1.0") double minimumRelevance,
        @DefaultValue("12000") @Min(500) @Max(100000) int maxContextCharacters,
        @DefaultValue("512") @Min(1) @Max(8192) int maxResponseTokens,
        @DefaultValue("20000") @Min(100) @Max(120000) int providerTimeoutMillis
) {
}
