package com.rpa.infojobs.robot;

import com.rpa.infojobs.config.RobotProperties;
import com.rpa.infojobs.exception.RobotExecutionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.MalformedURLException;
import java.net.URL;
import java.time.Duration;
import java.util.List;

/**
 * Cria uma instância nova de WebDriver por execução.
 *
 * Antes o driver era um bean Spring criado uma única vez e nunca encerrado:
 * o Chrome ficava vivo para sempre e, se a sessão caísse, o robô parava de
 * funcionar até reiniciar a aplicação. Agora cada execução abre e fecha a
 * própria sessão (o ChromeDriver é encerrado no finally do robô).
 *
 * Dois modos:
 *  - local:  ChromeDriver + Selenium Manager (resolve o driver sozinho);
 *  - remoto: Selenium Grid via SELENIUM_REMOTE_URL (recomendado em Docker).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SeleniumDriverFactory {

    private final RobotProperties properties;

    public WebDriver create() {
        ChromeOptions options = buildOptions();

        try {
            WebDriver driver;
            if (StringUtils.hasText(properties.getRemoteUrl())) {
                log.info("Conectando ao Selenium Grid em {}", properties.getRemoteUrl());
                driver = new RemoteWebDriver(new URL(properties.getRemoteUrl()), options);
            } else {
                log.info("Iniciando Chrome local (headless={})", properties.isHeadless());
                driver = new ChromeDriver(options);
            }

            applyTimeouts(driver);
            return driver;
        } catch (MalformedURLException ex) {
            throw new RobotExecutionException("SELENIUM_REMOTE_URL inválida: " + properties.getRemoteUrl(), ex);
        } catch (RuntimeException ex) {
            throw new RobotExecutionException("Não foi possível iniciar o navegador: " + ex.getMessage(), ex);
        }
    }

    private ChromeOptions buildOptions() {
        ChromeOptions options = new ChromeOptions();
        options.setPageLoadStrategy(PageLoadStrategy.NORMAL);

        if (StringUtils.hasText(properties.getChromeBinary())) {
            options.setBinary(properties.getChromeBinary());
        }

        if (StringUtils.hasText(properties.getChromedriverPath())) {
            System.setProperty("webdriver.chrome.driver", properties.getChromedriverPath());
        }

        options.addArguments(
                "--window-size=1920,1080",
                "--disable-notifications",
                "--disable-popup-blocking",
                "--disable-dev-shm-usage",
                "--disable-gpu",
                "--no-first-run",
                "--no-default-browser-check",
                "--lang=pt-BR",
                "--disable-blink-features=AutomationControlled",
                "--disable-features=Translate,OptimizationHints"
        );

        // Em container rodando como não-root, o sandbox do Chrome não inicia.
        if (isRunningInContainer()) {
            options.addArguments("--no-sandbox", "--disable-setuid-sandbox");
        }

        if (properties.isHeadless()) {
            options.addArguments("--headless=new");
        }

        options.setExperimentalOption("excludeSwitches", List.of("enable-automation"));
        return options;
    }

    private void applyTimeouts(WebDriver driver) {
        Duration pageLoad = properties.getPageLoadTimeout();
        driver.manage().timeouts().pageLoadTimeout(pageLoad);
        driver.manage().timeouts().scriptTimeout(pageLoad);
        // Implicit wait desligado de propósito: esperas implícitas + explícitas
        // juntas geram tempos imprevisíveis. Toda espera é explícita.
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
    }

    private boolean isRunningInContainer() {
        return System.getenv("KUBERNETES_SERVICE_HOST") != null
                || new java.io.File("/.dockerenv").exists()
                || "true".equalsIgnoreCase(System.getenv("RUNNING_IN_CONTAINER"));
    }
}
