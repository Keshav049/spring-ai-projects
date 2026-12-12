package com.example.assistant.source.domain;

public class InvalidSourceTransitionException extends RuntimeException {

    public InvalidSourceTransitionException() {
        super("The requested source lifecycle transition is not allowed");
    }
}
