package com.example.assistant.source.domain;

public class SourceNotFoundException extends RuntimeException {

    public SourceNotFoundException() {
        super("Source not found");
    }
}
