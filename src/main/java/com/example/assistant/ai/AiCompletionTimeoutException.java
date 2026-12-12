package com.example.assistant.ai;

public class AiCompletionTimeoutException extends RuntimeException {

    public AiCompletionTimeoutException() {
        super("The AI provider exceeded the configured response timeout");
    }
}
