package com.example.assistant.dto;

import java.time.Instant;
import java.util.Map;

public record ApiError(
        Instant timestamp,
        int status,
        String errorCode,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors
) {
}
