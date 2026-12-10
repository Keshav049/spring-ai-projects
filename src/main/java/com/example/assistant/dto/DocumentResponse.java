package com.example.assistant.dto;

import java.time.Instant;

public record DocumentResponse(String id, String title, String content, Instant createdAt) {
}
