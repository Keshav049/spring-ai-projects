package com.example.assistant.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class CivicDeskPrompt {

    private final String template;

    public CivicDeskPrompt() {
        try (var input = new ClassPathResource("prompts/civicdesk-system-v2.st").getInputStream()) {
            this.template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("CivicDesk system prompt could not be loaded", exception);
        }
    }

    public String forLanguage(String language) {
        String languageName = switch (language) {
            case "mr" -> "Marathi (mr)";
            case "hi" -> "Hindi (hi)";
            default -> "English (en)";
        };
        return template.replace("{{language}}", languageName);
    }
}
