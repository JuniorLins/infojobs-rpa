package com.rpa.infojobs.exception;

/** Falha ao iniciar ou executar o robô. */
public class RobotExecutionException extends RuntimeException {

    public RobotExecutionException(String message) {
        super(message);
    }

    public RobotExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
