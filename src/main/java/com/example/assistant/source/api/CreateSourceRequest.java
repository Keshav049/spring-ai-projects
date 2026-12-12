package com.example.assistant.source.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateSourceRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 1000) String description,
        @NotBlank @Size(max = 200) String issuingOrganization,
        @NotBlank @Size(max = 2048) @OfficialHttpsUrl String officialUrl,
        @NotBlank @Size(max = 12) @SupportedJurisdiction String jurisdiction,
        @NotBlank @Size(max = 80)
        @Pattern(regexp = "[a-z0-9][a-z0-9_-]*", message = "category must be a lowercase category code")
        String category,
        @PastOrPresent LocalDate publicationDate
) {
}
