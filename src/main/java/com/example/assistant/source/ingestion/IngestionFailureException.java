package com.example.assistant.source.ingestion;

import org.springframework.http.HttpStatus;

public class IngestionFailureException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus status;

    public IngestionFailureException(String errorCode, String message, HttpStatus status) {
        super(message);
        this.errorCode = errorCode;
        this.status = status;
    }

    public String errorCode() {
        return errorCode;
    }

    public HttpStatus status() {
        return status;
    }
}
