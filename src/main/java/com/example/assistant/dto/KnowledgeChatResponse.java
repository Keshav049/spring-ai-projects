package com.example.assistant.dto;

import java.util.List;

public record KnowledgeChatResponse(String answer, List<String> sourceDocumentIds) {
}
