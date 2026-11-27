package com.rpa.infojobs.tools;

import com.rpa.infojobs.InfojobsApplication;
import com.rpa.infojobs.model.User;
import com.rpa.infojobs.repository.UserRepository;
import com.rpa.infojobs.security.AesEncryptionService;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.Map;

/**
 * Utilitário de manutenção para redefinir senhas (sistema e InfoJobs).
 *
 * Não imprime senhas no console e não tem credenciais fixas no código.
 *
 * Uso:
 * <pre>
 * java -jar app.jar --email=fulano@dominio.com \
 *      --system-password=NovaSenha123 \
 *      --infojobs-password=SenhaDoInfoJobs
 * </pre>
 * A aplicação precisa das mesmas variáveis de ambiente do serviço
 * (DB_URL, DB_USER, DB_PASSWORD, INFOJOBS_AES_KEY, JWT_SECRET).
 */
public final class PasswordResetTool {

    private PasswordResetTool() {
    }

    public static void main(String[] args) {
        Map<String, String> params = parse(args);
        String email = params.get("email");

        if (email == null || email.isBlank()) {
            System.err.println("Informe --email=<e-mail do usuário>");
            System.exit(2);
            return;
        }

        String systemPassword = params.get("system-password");
        String infojobsPassword = params.get("infojobs-password");

        if ((systemPassword == null || systemPassword.isBlank())
                && (infojobsPassword == null || infojobsPassword.isBlank())) {
            System.err.println("Informe ao menos --system-password= ou --infojobs-password=");
            System.exit(2);
            return;
        }

        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(InfojobsApplication.class)
                .web(WebApplicationType.NONE)
                .properties(
                        "spring.main.banner-mode=off",
                        "app.seed.enabled=false",
                        "app.robot.auto-start-on-boot=false")
                .run()) {

            UserRepository userRepository = context.getBean(UserRepository.class);
            PasswordEncoder passwordEncoder = context.getBean(PasswordEncoder.class);
            AesEncryptionService aesEncryptionService = context.getBean(AesEncryptionService.class);

            User user = userRepository.findByEmailIgnoreCase(email.trim())
                    .orElse(null);

            if (user == null) {
                System.err.println("Usuário não encontrado: " + email);
                System.exit(1);
                return;
            }

            if (systemPassword != null && !systemPassword.isBlank()) {
                user.setPassword(passwordEncoder.encode(systemPassword));
                System.out.println("Senha do sistema atualizada.");
            }

            if (infojobsPassword != null && !infojobsPassword.isBlank()) {
                user.setInfojobsPassword(aesEncryptionService.encrypt(infojobsPassword));
                System.out.println("Senha do InfoJobs atualizada (AES-GCM).");
            }

            user.setActive(true);
            userRepository.save(user);
            System.out.println("Concluído para o usuário " + user.getId());
        }

        System.exit(0);
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> params = new HashMap<>();
        for (String arg : args) {
            if (!arg.startsWith("--")) {
                continue;
            }
            int separator = arg.indexOf('=');
            if (separator < 0) {
                continue;
            }
            params.put(arg.substring(2, separator), arg.substring(separator + 1));
        }
        return params;
    }
}
