package com.rpa.infojobs.service;

import com.rpa.infojobs.exception.RobotBusyException;
import com.rpa.infojobs.robot.InfojobsRobot;
import com.rpa.infojobs.robot.RobotExecution;
import com.rpa.infojobs.robot.RobotStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Ponto único de entrada para execuções do robô.
 *
 * O controle de "só uma execução por vez" é atômico (compareAndSet), então
 * duas requisições simultâneas não conseguem mais iniciar duas execuções —
 * o que acontecia antes, quando o controller checava {@code isRunning()}
 * e disparava a tarefa logo depois (TOCTOU).
 */
@Service
@Slf4j
public class RobotService {

    private final InfojobsRobot infojobsRobot;
    private final ThreadPoolTaskExecutor robotExecutor;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicReference<RobotExecution> lastExecution = new AtomicReference<>();

    public RobotService(InfojobsRobot infojobsRobot,
                        @Qualifier("robotTaskExecutor") ThreadPoolTaskExecutor robotExecutor) {
        this.infojobsRobot = infojobsRobot;
        this.robotExecutor = robotExecutor;
    }

    /**
     * Dispara a execução em background.
     *
     * @throws RobotBusyException se já existe execução em andamento ou a fila está cheia
     */
    public RobotStatus iniciar(UUID userId) {
        if (!running.compareAndSet(false, true)) {
            throw new RobotBusyException("Já existe uma execução do robô em andamento. Aguarde o término.");
        }

        RobotExecution execution = new RobotExecution(userId);
        lastExecution.set(execution);

        try {
            robotExecutor.execute(() -> executar(execution));
        } catch (RejectedExecutionException ex) {
            running.set(false);
            execution.fail("Fila de execução cheia");
            execution.finish();
            throw new RobotBusyException("Fila de execução do robô cheia. Tente novamente em instantes.");
        }

        return execution.toStatus(true);
    }

    /**
     * Executa de forma síncrona (usado pelo agendador e pelo auto-start).
     *
     * @return true se executou; false se já havia execução em andamento
     */
    public boolean executarBloqueante(UUID userId) {
        if (!running.compareAndSet(false, true)) {
            log.warn("Robô já em execução; execução agendada ignorada");
            return false;
        }

        RobotExecution execution = new RobotExecution(userId);
        lastExecution.set(execution);
        executar(execution);
        return true;
    }

    public RobotStatus status() {
        RobotExecution execution = lastExecution.get();
        if (execution == null) {
            return RobotStatus.idle();
        }
        return execution.toStatus(running.get());
    }

    public boolean isRunning() {
        return running.get();
    }

    private void executar(RobotExecution execution) {
        long startedAt = System.nanoTime();
        log.info("Iniciando execução {} para o usuário {}", execution.executionId(), execution.userId());

        try {
            infojobsRobot.executar(execution);
        } catch (Exception ex) {
            log.error("Execução {} falhou: {}", execution.executionId(), ex.getMessage(), ex);
            execution.fail(ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
        } finally {
            execution.finish();
            running.set(false);
            long seconds = (System.nanoTime() - startedAt) / 1_000_000_000L;
            log.info("Execução {} encerrada em {}s", execution.executionId(), seconds);
        }
    }
}
