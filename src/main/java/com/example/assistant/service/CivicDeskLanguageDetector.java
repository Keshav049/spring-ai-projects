package com.example.assistant.service;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

@Component
public class CivicDeskLanguageDetector {

    private static final Set<String> MARATHI_MARKERS = Set.of(
            "आहे", "आहेत", "साठी", "कसे", "कशी", "करावे", "करावा", "करायचे", "मिळेल", "कागदपत्रे"
    );
    private static final Set<String> HINDI_MARKERS = Set.of(
            "है", "हैं", "लिए", "कैसे", "कैसी", "चाहिए", "आवेदन", "दस्तावेज", "करें"
    );

    public String detect(String requestedLanguage, String question) {
        if (requestedLanguage != null && !requestedLanguage.isBlank()
                && !requestedLanguage.equalsIgnoreCase("auto")) {
            return requestedLanguage.toLowerCase(Locale.ROOT);
        }
        if (question.codePoints().noneMatch(codePoint -> codePoint >= 0x0900 && codePoint <= 0x097F)) {
            return "en";
        }
        String normalized = question.toLowerCase(Locale.ROOT);
        if (MARATHI_MARKERS.stream().anyMatch(normalized::contains)) {
            return "mr";
        }
        if (HINDI_MARKERS.stream().anyMatch(normalized::contains)) {
            return "hi";
        }
        return "hi";
    }
}
