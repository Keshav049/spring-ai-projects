package com.example.assistant.source.embedding;

public class SemanticRetrievalUnavailableException extends RuntimeException {

    public SemanticRetrievalUnavailableException(String message) {
        super(message);
    }

    public SemanticRetrievalUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
