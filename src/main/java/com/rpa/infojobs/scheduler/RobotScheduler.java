package com.rpa.infojobs.scheduler;

import com.rpa.infojobs.model.User;
import com.rpa.infojobs.model.UserRole;
import com.rpa.infojobs.repository.UserRepository;
import com.rpa.infojobs.service.RobotService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Execução periódica para todos os usuários ativos.
 *
 * Antes o agendador chamava o robô sem carregar credenciais nenhuma —
 * a execução das 08h/12h/18h falhava sempre. Agora cada usuário ativo é
 * executado em sequência, respeitando o lock de execução única.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RobotScheduler {

    private final RobotService robotService;
    private final UserRepository userRepository;

    @Scheduled(cron = "${app.robot.cron:0 0 8,12,18 * * *}", zone = "${app.robot.timezone:America/Sao_Paulo}")
    public void executarAgendado() {
        List<User> usuarios = userRepository.findAllByActiveTrueAndRoleIn(
                List.of(UserRole.ADMIN, UserRole.CANDIDATE));

        if (usuarios.isEmpty()) {
            log.warn("Execução agendada sem usuários ativos — nada a fazer");
            return;
        }

        log.info("Execução agendada iniciada para {} usuário(s)", usuarios.size());

        for (User usuario : usuarios) {
            if (!robotService.executarBloqueante(usuario.getId())) {
                log.warn("Robô ocupado; interrompendo o restante da execução agendada");
                return;
            }
        }

        log.info("Execução agendada concluída");
    }
}
