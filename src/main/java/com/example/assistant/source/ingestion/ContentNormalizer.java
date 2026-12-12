package com.example.assistant.source.ingestion;

import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component
public class ContentNormalizer {

    public String normalize(String text) {
        String normalizedNewlines = text.replace("\r\n", "\n").replace('\r', '\n');
        return Arrays.stream(normalizedNewlines.split("\n", -1))
                .map(line -> line.replaceAll("[\\p{Zs}\\t]+", " ").strip())
                .collect(java.util.stream.Collectors.joining("\n"))
                .replaceAll("[\\p{Cc}&&[^\\n\\t]]", "")
                .replaceAll("\n[ \\t]*\n(?:[ \\t]*\n)+", "\n\n")
                .strip();
    }
}
