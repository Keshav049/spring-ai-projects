package com.example.assistant.dto;

import java.util.List;

public record SearchResponse(List<DocumentResponse> results) {
}
