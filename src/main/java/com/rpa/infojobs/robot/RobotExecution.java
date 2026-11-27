package com.rpa.infojobs.robot;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Estado de uma execução do robô.
 *
 * Vive só na memória do processo (é telemetria, não dado de negócio). O que
 * precisa sobreviver a um restart já está persistido na tabela de vagas.
 */
public final class RobotExecution {

    private final String executionId;
    private final UUID userId;
    private final LocalDateTime startedAt = LocalDateTime.now();
    private final AtomicInteger vagasCapturadas = new AtomicInteger();
    private final AtomicInteger candidaturasEnviadas = new AtomicInteger();

    private volatile LocalDateTime finishedAt;
    private volatile String currentStep = "INICIANDO";
    private volatile String lastError;

    public RobotExecution(UUID userId) {
        this.userId = userId;
        this.executionId = UUID.randomUUID().toString().substring(0, 8);
    }

    public String executionId() {
        return executionId;
    }

    public UUID userId() {
        return userId;
    }

    public void step(String step) {
        this.currentStep = step;
    }

    public void vagaCapturada() {
        vagasCapturadas.incrementAndGet();
    }

    public void candidaturaEnviada() {
        candidaturasEnviadas.incrementAndGet();
    }

    public int vagasCapturadas() {
        return vagasCapturadas.get();
    }

    public int candidaturasEnviadas() {
        return candidaturasEnviadas.get();
    }

    public void fail(String message) {
        this.lastError = message;
    }

    public void finish() {
        this.finishedAt = LocalDateTime.now();
        this.currentStep = "FINALIZADO";
    }

    public RobotStatus toStatus(boolean running) {
        return new RobotStatus(
                running,
                executionId,
                userId,
                startedAt,
                finishedAt,
                vagasCapturadas.get(),
                candidaturasEnviadas.get(),
                currentStep,
                lastError
        );
    }
}
