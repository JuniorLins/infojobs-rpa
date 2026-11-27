package com.rpa.infojobs.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Tudo que diz respeito à execução do robô: driver, limites e agendamento.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.robot")
public class RobotProperties {

    /** Executa o navegador sem interface gráfica. */
    private boolean headless = true;

    /**
     * URL do Selenium Grid. Quando preenchida, o driver é remoto
     * (recomendado em Docker) e o container da aplicação não precisa
     * de Chrome instalado.
     */
    private String remoteUrl;

    /** Caminho do binário do Chrome (vazio = deixa o driver decidir). */
    private String chromeBinary;

    /** Caminho do chromedriver (vazio = Selenium Manager resolve). */
    private String chromedriverPath;

    private Duration pageLoadTimeout = Duration.ofSeconds(45);
    private Duration elementTimeout = Duration.ofSeconds(15);
    private Duration shortTimeout = Duration.ofSeconds(5);

    /** Teto de vagas processadas por execução (proteção contra loop). */
    private int maxVagasPorExecucao = 20;

    /** Pausa entre vagas para não sobrecarregar o site. */
    private Duration delayEntreVagas = Duration.ofSeconds(2);

    private String screenshotsDir = "./screenshots";
    private boolean screenshotOnError = true;

    /** Cron do agendamento (6 campos). */
    private String cron = "0 0 8,12,18 * * *";
    private String timezone = "America/Sao_Paulo";

    private boolean autoStartOnBoot = false;
    private String autoStartUserEmail;
}
