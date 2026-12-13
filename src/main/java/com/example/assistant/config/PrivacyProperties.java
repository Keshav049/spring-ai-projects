package com.example.assistant.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.privacy")
public record PrivacyProperties(
        @Min(1) @Max(36500) int answerContentRetentionDays,
        @Min(1) @Max(36500) int feedbackRetentionDays
) {
    public PrivacyProperties {
        if (answerContentRetentionDays > feedbackRetentionDays) {
            throw new IllegalArgumentException(
                    "Answer content retention cannot exceed feedback record retention"
            );
        }
    }
}
