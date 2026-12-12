package com.example.assistant.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CivicDeskLanguageDetectorTest {

    private final CivicDeskLanguageDetector detector = new CivicDeskLanguageDetector();

    @Test
    void detectsEnglishHindiAndMarathiAndHonorsExplicitLanguage() {
        assertThat(detector.detect("auto", "How do I apply?")).isEqualTo("en");
        assertThat(detector.detect("auto", "आवेदन कैसे करें")).isEqualTo("hi");
        assertThat(detector.detect("auto", "अर्ज कसा करावा?")).isEqualTo("mr");
        assertThat(detector.detect("mr", "How do I apply?")).isEqualTo("mr");
    }
}
