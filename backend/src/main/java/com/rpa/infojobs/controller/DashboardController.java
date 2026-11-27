package com.rpa.infojobs.controller;

import com.rpa.infojobs.dto.response.RobotStatusResponse;
import com.rpa.infojobs.model.User;
import com.rpa.infojobs.service.RobotService;
import com.rpa.infojobs.service.VagaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final VagaService vagaService;
    private final RobotService robotService;

    public record DashboardSummary(
            long totalVagas,
            long totalCandidaturas,
            boolean robotRunning,
            String currentStep,
            LocalDateTime timestamp
    ) {
    }

    @GetMapping("/summary")
    public ResponseEntity<DashboardSummary> summary(@AuthenticationPrincipal User usuario) {
        RobotStatusResponse status = RobotStatusResponse.from(robotService.status());

        return ResponseEntity.ok(new DashboardSummary(
                vagaService.countByUser(usuario.getId()),
                vagaService.countCandidaturas(usuario.getId()),
                status.running(),
                status.currentStep(),
                LocalDateTime.now()
        ));
    }
}
