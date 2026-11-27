package com.rpa.infojobs.exception;

/** Conflito de unicidade: e-mail ou credencial já cadastrada. */
public class UserAlreadyExistsException extends RuntimeException {

    public UserAlreadyExistsException(String message) {
        super(message);
    }
}
