package com.example.assistant.model;

import java.time.Instant;

public record KnowledgeDocument(
        String id,
        String title,
        String content,
        Instant createdAt
) {
}
