package com.rpa.infojobs.exception;

/** Já existe uma execução do robô em andamento. */
public class RobotBusyException extends RuntimeException {

    public RobotBusyException(String message) {
        super(message);
    }
}
