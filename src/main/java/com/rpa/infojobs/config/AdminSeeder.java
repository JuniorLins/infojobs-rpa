package com.rpa.infojobs.config;

import com.rpa.infojobs.model.User;
import com.rpa.infojobs.model.UserRole;
import com.rpa.infojobs.repository.UserRepository;
import com.rpa.infojobs.security.AesEncryptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * Cria o usuário ADMIN inicial — somente quando app.seed.enabled=true.
 *
 * Antes esta classe rodava sempre e criava um admin com credenciais fixas
 * no código. Agora:
 *  - é opt-in (SEED_ENABLED);
 *  - lê credenciais do ambiente;
 *  - não loga senha;
 *  - avisa para trocar a senha no primeiro acesso.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminSeeder implements ApplicationRunner {

    private final SeedProperties seedProperties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AesEncryptionService aesEncryptionService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedProperties.isEnabled()) {
            return;
        }

        String email = normalize(seedProperties.getAdminEmail());
        String password = seedProperties.getAdminPassword();

        if (!StringUtils.hasText(email) || !StringUtils.hasText(password)) {
            log.warn("SEED habilitado, mas SEED_ADMIN_EMAIL/SEED_ADMIN_PASSWORD não foram informados. Seed ignorado.");
            return;
        }

        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.info("Seed: usuário ADMIN já existe ({})", email);
            return;
        }

        String infojobsEmail = normalize(seedProperties.getInfojobsEmail());
        String infojobsPassword = seedProperties.getInfojobsPassword();

        if (!StringUtils.hasText(infojobsEmail) || !StringUtils.hasText(infojobsPassword)) {
            log.warn("Seed: SEED_INFOJOBS_EMAIL/SEED_INFOJOBS_PASSWORD ausentes. "
                    + "O usuário ADMIN será criado, mas o robô não conseguirá logar até essas credenciais "
                    + "serem cadastradas.");
            infojobsEmail = "nao-configurado@local";
            infojobsPassword = "nao-configurado";
        }

        User admin = User.builder()
                .email(email)
                .password(passwordEncoder.encode(password))
                .name("Administrador")
                .infojobsEmail(infojobsEmail)
                .infojobsPassword(aesEncryptionService.encrypt(infojobsPassword))
                .role(UserRole.ADMIN)
                .active(true)
                .build();

        userRepository.save(admin);
        log.warn("Seed: usuário ADMIN criado ({}). Troque a senha no primeiro acesso e desligue SEED_ENABLED.",
                email);
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
