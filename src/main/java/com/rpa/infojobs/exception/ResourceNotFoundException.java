package com.rpa.infojobs.exception;

/** Recurso inexistente. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
