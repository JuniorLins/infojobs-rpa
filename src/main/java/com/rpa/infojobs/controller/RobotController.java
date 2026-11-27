package com.rpa.infojobs.controller;

import com.rpa.infojobs.dto.response.RobotStatusResponse;
import com.rpa.infojobs.model.User;
import com.rpa.infojobs.service.RobotService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Controle do robô.
 *
 * POST devolve 202 Accepted imediatamente: a execução leva minutos e roda em
 * outra thread. O cliente acompanha por GET /api/robot/status.
 */
@RestController
@RequestMapping("/api/robot")
@RequiredArgsConstructor
public class RobotController {

    private final RobotService robotService;

    @PostMapping("/executar")
    public ResponseEntity<RobotStatusResponse> executar(@AuthenticationPrincipal User usuario) {
        return ResponseEntity.accepted().body(
                RobotStatusResponse.from(robotService.iniciar(usuario.getId())));
    }

    /** Permite que um ADMIN dispare o robô para outro usuário. */
    @PostMapping("/executar/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RobotStatusResponse> executarPara(@PathVariable UUID userId) {
        return ResponseEntity.accepted().body(
                RobotStatusResponse.from(robotService.iniciar(userId)));
    }

    @GetMapping("/status")
    public ResponseEntity<RobotStatusResponse> status() {
        return ResponseEntity.ok(RobotStatusResponse.from(robotService.status()));
    }
}
