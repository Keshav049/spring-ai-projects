package com.example.assistant.source.ingestion;

import java.util.List;

public record ParsedSourceDocument(String format, String content, List<ExtractedPage> pages) {
}
