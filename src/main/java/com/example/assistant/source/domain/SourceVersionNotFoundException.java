package com.example.assistant.source.domain;

public class SourceVersionNotFoundException extends RuntimeException {

    public SourceVersionNotFoundException() {
        super("Source version not found");
    }
}
