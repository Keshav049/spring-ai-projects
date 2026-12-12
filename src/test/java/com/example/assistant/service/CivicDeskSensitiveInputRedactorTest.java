package com.example.assistant.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CivicDeskSensitiveInputRedactorTest {

    private final CivicDeskSensitiveInputRedactor redactor = new CivicDeskSensitiveInputRedactor();

    @Test
    void redactsAadhaarLikeNumbersPhonesAndEmailAddresses() {
        assertThat(redactor.redact("ID 1234 5678 9012, phone +91 9876543210, email a.person@example.org"))
                .isEqualTo("ID [REDACTED ID], phone [REDACTED PHONE], email [REDACTED EMAIL]");
    }
}
