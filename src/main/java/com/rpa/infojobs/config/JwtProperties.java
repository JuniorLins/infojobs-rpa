package com.rpa.infojobs.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuração do JWT. A chave vem do ambiente (base64, mínimo 32 bytes).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    /** Chave HMAC em Base64. Obrigatória em produção. */
    private String secret;

    /** Tempo de vida do token. */
    private Duration expiration = Duration.ofHours(8);

    /** Emissor gravado no claim 'iss'. */
    private String issuer = "infojobs-rpa";
}
