package com.rpa.infojobs.robot;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Foto imutável do estado do robô, exposta pela API.
 */
public record RobotStatus(
        boolean running,
        String executionId,
        UUID userId,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        int vagasCapturadas,
        int candidaturasEnviadas,
        String currentStep,
        String lastError
) {

    public static RobotStatus idle() {
        return new RobotStatus(false, null, null, null, null, 0, 0, "OCIOSO", null);
    }
}
