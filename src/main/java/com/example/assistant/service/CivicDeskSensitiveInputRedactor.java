package com.example.assistant.service;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
public class CivicDeskSensitiveInputRedactor {

    private static final Pattern AADHAAR_LIKE_NUMBER =
            Pattern.compile("(?<!\\d)(?:\\d[\\s-]?){11}\\d(?!\\d)");
    private static final Pattern INDIAN_PHONE_NUMBER =
            Pattern.compile("(?<!\\d)(?:\\+?91[\\s-]?)?[6-9]\\d{9}(?!\\d)");
    private static final Pattern EMAIL =
            Pattern.compile("(?i)(?<![\\w.+-])[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}");
    private static final Pattern PAN =
            Pattern.compile("(?i)(?<![A-Z0-9])[A-Z]{5}\\d{4}[A-Z](?![A-Z0-9])");

    public String redact(String text) {
        String phoneRedacted = INDIAN_PHONE_NUMBER.matcher(text).replaceAll("[REDACTED PHONE]");
        String identifierRedacted = AADHAAR_LIKE_NUMBER.matcher(phoneRedacted).replaceAll("[REDACTED ID]");
        String emailRedacted = EMAIL.matcher(identifierRedacted).replaceAll("[REDACTED EMAIL]");
        return PAN.matcher(emailRedacted).replaceAll("[REDACTED ID]");
    }
}
