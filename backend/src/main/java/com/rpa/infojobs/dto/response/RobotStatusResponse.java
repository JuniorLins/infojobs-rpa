package com.rpa.infojobs.dto.response;

import com.rpa.infojobs.robot.RobotStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record RobotStatusResponse(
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

    public static RobotStatusResponse from(RobotStatus status) {
        return new RobotStatusResponse(
                status.running(),
                status.executionId(),
                status.userId(),
                status.startedAt(),
                status.finishedAt(),
                status.vagasCapturadas(),
                status.candidaturasEnviadas(),
                status.currentStep(),
                status.lastError()
        );
    }
}
