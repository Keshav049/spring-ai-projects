package com.example.assistant.service;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class CivicDeskLanguageDetector {

    private static final Pattern WORDS = Pattern.compile("[\\p{L}\\p{M}]+");
    private static final Set<String> ENGLISH_MARKERS = Set.of(
            "how", "what", "where", "when", "which", "who", "why", "can", "could",
            "do", "does", "is", "are", "the", "for", "please", "apply", "documents",
            "required", "need", "submit", "application", "proof", "residence", "form"
    );
    private static final Set<String> MARATHI_MARKERS = Set.of(
            "अर्ज", "कसा", "कशी", "कसे", "करावा", "करावी", "करायचे", "मिळेल",
            "कागदपत्रे", "आहे", "आहेत", "साठी", "मला", "कोणते", "कुठे", "भरावे",
            "कागदपत्र", "दाखला", "मिळते", "माझा", "माझी", "काय", "पाहिजे", "पाहिजेत"
    );
    private static final Set<String> HINDI_MARKERS = Set.of(
            "आवेदन", "कैसे", "कैसी", "कैसा", "करें", "चाहिए", "दस्तावेज", "है",
            "हैं", "लिए", "मिलेगा", "क्या", "कहाँ", "मुझे", "कौनसे", "जमा",
            "प्रमाण", "पत्र", "दस्तावेज़", "करना", "कहां"
    );
    private static final Set<String> SHARED_INDIC_MARKERS = Set.of("योजना", "सेवा", "लाभ");
    private static final Set<String> ROMANIZED_MARATHI_MARKERS = Set.of(
            "aahe", "ahe", "aahet", "ahet", "sathi", "mala", "maza", "majha", "mazi",
            "majhi", "kasa", "kashi", "kase", "karava", "karavi", "karaycha", "karaychi",
            "pahije", "kagadjpatre", "kagadpatra", "arj", "bharava", "kuthe", "kutha",
            "kontya", "mahiti", "milega"
    );
    private static final Set<String> ROMANIZED_HINDI_MARKERS = Set.of(
            "hai", "hain", "ke", "liye", "kaise", "kaisa", "kaisi", "kya", "kahan",
            "mujhe", "chahiye", "dastavez", "aavedan", "jama", "kare", "karen", "bataye",
            "bataiye", "kaun", "praman", "patra", "form"
    );

    public Detection detect(String question) {
        String normalized = Normalizer.normalize(question, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT);
        String[] tokens = WORDS.matcher(normalized).results()
                .map(match -> match.group())
                .toArray(String[]::new);
        if (tokens.length == 0) {
            return Detection.uncertain();
        }

        boolean hasDevanagari = normalized.codePoints()
                .anyMatch(codePoint -> codePoint >= 0x0900 && codePoint <= 0x097F);
        if (hasDevanagari) {
            return detectIndicOrMixed(tokens);
        }
        return detectLatin(tokens);
    }

    public String answerLanguage(String requestedLanguage, Detection detection) {
        if (requestedLanguage != null && !requestedLanguage.isBlank()
                && !requestedLanguage.equalsIgnoreCase("auto")) {
            return requestedLanguage.toLowerCase(Locale.ROOT);
        }
        return detection.language().equals("und") ? "en" : detection.language();
    }

    private static Detection detectLatin(String[] tokens) {
        int marathiScore = score(tokens, ROMANIZED_MARATHI_MARKERS);
        int hindiScore = score(tokens, ROMANIZED_HINDI_MARKERS);
        if (marathiScore >= 2 && marathiScore - hindiScore >= 1) {
            return new Detection("mr", Math.min(0.9, marathiScore / 4.0));
        }
        if (hindiScore >= 2 && hindiScore - marathiScore >= 1) {
            return new Detection("hi", Math.min(0.9, hindiScore / 4.0));
        }
        int englishScore = score(tokens, ENGLISH_MARKERS);
        if (marathiScore == 0 && hindiScore == 0 && englishScore >= 2) {
            return new Detection("en", Math.min(1.0, englishScore / 3.0));
        }
        return Detection.uncertain();
    }

    private static Detection detectIndicOrMixed(String[] tokens) {
        int marathiScore = 0;
        int hindiScore = 0;
        for (String token : tokens) {
            if (token.codePoints().anyMatch(codePoint -> codePoint >= 0x0900 && codePoint <= 0x097F)) {
                if (MARATHI_MARKERS.contains(token)) {
                    marathiScore += 2;
                } else if (HINDI_MARKERS.contains(token)) {
                    hindiScore += 2;
                } else if (SHARED_INDIC_MARKERS.contains(token)) {
                    marathiScore++;
                    hindiScore++;
                }
            } else {
                marathiScore += markerWeight(token, ROMANIZED_MARATHI_MARKERS);
                hindiScore += markerWeight(token, ROMANIZED_HINDI_MARKERS);
            }
        }
        if (marathiScore >= 4 && marathiScore - hindiScore >= 2) {
            return new Detection("mr", Math.min(0.95, marathiScore / 6.0));
        }
        if (hindiScore >= 4 && hindiScore - marathiScore >= 2) {
            return new Detection("hi", Math.min(0.95, hindiScore / 6.0));
        }
        return Detection.uncertain();
    }

    private static int score(String[] tokens, Set<String> markers) {
        return (int) Arrays.stream(tokens).filter(markers::contains).count();
    }

    private static int markerWeight(String token, Set<String> markers) {
        return markers.contains(token) ? 2 : 0;
    }

    public record Detection(String language, double confidence) {

        private static Detection uncertain() {
            return new Detection("und", 0.0);
        }
    }
}
