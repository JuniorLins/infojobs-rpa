package com.rpa.infojobs.exception;

/** Falha ao criptografar/descriptografar credencial sensível. */
public class CredentialEncryptionException extends RuntimeException {

    public CredentialEncryptionException(String message) {
        super(message);
    }

    public CredentialEncryptionException(String message, Throwable cause) {
        super(message, cause);
    }
}
