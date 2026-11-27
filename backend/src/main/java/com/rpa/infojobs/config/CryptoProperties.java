package com.rpa.infojobs.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Chave usada para criptografar as senhas do InfoJobs (AES-256-GCM).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.crypto")
public class CryptoProperties {

    /** Chave simétrica; precisa ter 16, 24 ou 32 bytes (UTF-8). */
    private String key;
}
