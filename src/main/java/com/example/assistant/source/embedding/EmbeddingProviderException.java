package com.example.assistant.source.embedding;

public class EmbeddingProviderException extends RuntimeException {

    private final FailureType failureType;

    public EmbeddingProviderException(FailureType failureType) {
        super("Embedding provider request failed: " + failureType.name());
        this.failureType = failureType;
    }

    public EmbeddingProviderException(FailureType failureType, Throwable cause) {
        super("Embedding provider request failed: " + failureType.name(), cause);
        this.failureType = failureType;
    }

    public FailureType failureType() {
        return failureType;
    }

    public enum FailureType {
        TIMEOUT,
        RATE_LIMITED,
        SERVER_ERROR,
        AUTHENTICATION,
        CLIENT_ERROR,
        INVALID_RESPONSE,
        UNKNOWN
    }
}
