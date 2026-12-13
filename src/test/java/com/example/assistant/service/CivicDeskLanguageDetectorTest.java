package com.example.assistant.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CivicDeskLanguageDetectorTest {

    private final CivicDeskLanguageDetector detector = new CivicDeskLanguageDetector();

    @Test
    void detectsEnglishHindiAndMarathi() {
        assertThat(detector.detect("How do I apply?").language()).isEqualTo("en");
        assertThat(detector.detect("आवेदन कैसे करें").language()).isEqualTo("hi");
        assertThat(detector.detect("अर्ज कसा करावा?").language()).isEqualTo("mr");
    }

    @Test
    void doesNotGuessWhenShortOrMixedScriptQuestionIsAmbiguous() {
        assertThat(detector.detect("हे").language()).isEqualTo("und");
        assertThat(detector.detect("मला help").language()).isEqualTo("und");
        assertThat(detector.detect("apply").language()).isEqualTo("und");
        assertThat(detector.detect("योजना").language()).isEqualTo("und");
        assertThat(detector.answerLanguage("auto", detector.detect("हे"))).isEqualTo("en");
    }

    @Test
    void explicitPreferenceOverridesDetectionAndKeepsAutodetectionMetadataSeparate() {
        CivicDeskLanguageDetector.Detection detected = detector.detect("How do I apply?");

        assertThat(detected.language()).isEqualTo("en");
        assertThat(detector.answerLanguage("mr", detected)).isEqualTo("mr");
    }

    @Test
    void detectsConservativeRomanizedMarathiAndHindiAndLeavesUnclearQueriesUncertain() {
        assertThat(detector.detect("quels justificatifs faut-il fournir").language()).isEqualTo("und");
        assertThat(detector.detect("mala yojana pahije").language()).isEqualTo("mr");
        assertThat(detector.detect("mujhe yojana ke liye kya chahiye").language()).isEqualTo("hi");
        assertThat(detector.detect("mala scheme sathi documents pahije").language()).isEqualTo("mr");
        assertThat(detector.detect("mujhe scheme ke liye documents chahiye").language()).isEqualTo("hi");
        assertThat(detector.detect("application साठी documents").language()).isEqualTo("und");
        assertThat(detector.detect("योजना application साठी documents पाहिजेत").language()).isEqualTo("mr");
        assertThat(detector.detect("हो").language()).isEqualTo("und");
        assertThat(detector.detect("आहे़").language()).isEqualTo("und");
        assertThat(detector.answerLanguage("auto", detector.detect("quels justificatifs"))).isEqualTo("en");
    }
}
