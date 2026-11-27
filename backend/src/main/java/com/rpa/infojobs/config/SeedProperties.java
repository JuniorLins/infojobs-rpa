package com.rpa.infojobs.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Criação do usuário administrativo inicial.
 * Desligado por padrão: em produção, ligue apenas na primeira subida.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.seed")
public class SeedProperties {

    private boolean enabled = false;

    private String adminEmail;
    private String adminPassword;

    private String infojobsEmail;
    private String infojobsPassword;
}
