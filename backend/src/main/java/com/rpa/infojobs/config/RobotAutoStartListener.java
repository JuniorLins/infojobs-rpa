package com.rpa.infojobs.config;

import com.rpa.infojobs.exception.RobotBusyException;
import com.rpa.infojobs.model.User;
import com.rpa.infojobs.repository.UserRepository;
import com.rpa.infojobs.service.RobotService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Dispara o robô no boot quando configurado (robot.auto-start-on-boot).
 * A execução vai para o executor do robô — não bloqueia a subida da aplicação.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RobotAutoStartListener {

    private final RobotProperties robotProperties;
    private final RobotService robotService;
    private final UserRepository userRepository;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!robotProperties.isAutoStartOnBoot()) {
            log.debug("Auto-start do robô desabilitado");
            return;
        }

        String email = robotProperties.getAutoStartUserEmail();
        if (!StringUtils.hasText(email)) {
            log.warn("Auto-start habilitado, mas app.robot.auto-start-user-email está vazio");
            return;
        }

        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElse(null);

        if (user == null) {
            log.warn("Auto-start: usuário não encontrado para o e-mail configurado");
            return;
        }

        try {
            robotService.iniciar(user.getId());
            log.info("Auto-start do robô disparado para o usuário {}", user.getId());
        } catch (RobotBusyException ex) {
            log.warn("Auto-start ignorado: {}", ex.getMessage());
        }
    }
}
