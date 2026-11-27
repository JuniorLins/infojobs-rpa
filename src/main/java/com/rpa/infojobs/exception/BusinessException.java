package com.rpa.infojobs.exception;

/** Regra de negócio violada (o pedido é válido, mas não pode ser atendido). */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }
}
