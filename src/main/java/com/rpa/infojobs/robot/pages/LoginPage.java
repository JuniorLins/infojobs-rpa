package com.rpa.infojobs.robot.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import java.time.Duration;

/**
 * Página de login do InfoJobs (fluxo em duas etapas: e-mail → senha).
 *
 * Os seletores por id (#Email / #Password) são os mais estáveis; os
 * fallbacks existem porque o site muda o HTML com frequência.
 */
public class LoginPage extends BasePage {

    private static final String URL_LOGIN = "https://login.infojobs.com.br/Account/Login";

    private static final By EMAIL_FIELD = By.id("Email");
    private static final By PASSWORD_FIELD = By.id("Password");

    private static final By EMAIL_FALLBACKS = By.cssSelector("input[type='email'], input[name='Email']");
    private static final By PASSWORD_FALLBACKS = By.cssSelector("input[type='password'], input[name='Password']");

    private static final By CONTINUE_BUTTON = By.xpath(
            "//form[@id='loginForm']//button | //button[contains(., 'Continuar') or contains(., 'CONTINUAR')]");
    private static final By ACCESS_BUTTON = By.xpath(
            "//form[@id='loginForm']//button | //button[contains(., 'Acessar') or contains(., 'ACESSAR')]");

    private static final By COOKIE_POPUP = By.id("didomi-popup");
    private static final By LOGGED_AREA = By.cssSelector(
            "a[href*='/candidate'], a[href*='minha-conta'], [class*='user-menu'], [data-testid='user-menu']");

    public LoginPage(WebDriver driver, Duration elementTimeout, Duration shortTimeout) {
        super(driver, elementTimeout, shortTimeout);
    }

    public boolean fazerLogin(String email, String password) {
        log.info("Iniciando login no InfoJobs para {}", maskEmail(email));

        abrirPagina();
        fecharCookies();

        preencher(EMAIL_FIELD, EMAIL_FALLBACKS, email, "e-mail");
        clicarContinuar();

        preencher(PASSWORD_FIELD, PASSWORD_FALLBACKS, password, "senha");
        clicarAcessar();

        fecharModalPremium();
        return aguardarAreaLogada();
    }

    public void abrirPagina() {
        log.info("Abrindo página de login");
        driver.get(URL_LOGIN);
        waitFor(ExpectedConditions.or(
                ExpectedConditions.presenceOfElementLocated(EMAIL_FIELD),
                ExpectedConditions.presenceOfElementLocated(EMAIL_FALLBACKS)));
        fecharCookies();
    }

    private void preencher(By primary, By fallback, String value, String descricao) {
        WebElement field = waitFirstVisible(primary, fallback);
        field.clear();
        field.sendKeys(value);
        log.debug("Campo de {} preenchido", descricao);
    }

    private void clicarContinuar() {
        WebElement button = waitFirstVisible(CONTINUE_BUTTON);
        clickJs(button);
        // A segunda etapa (senha) precisa aparecer antes de seguir
        waitFor(ExpectedConditions.or(
                ExpectedConditions.visibilityOfElementLocated(PASSWORD_FIELD),
                ExpectedConditions.visibilityOfElementLocated(PASSWORD_FALLBACKS)));
        log.debug("Etapa de e-mail concluída");
    }

    private void clicarAcessar() {
        WebElement button = waitFirstVisible(ACCESS_BUTTON);
        clickJs(button);
        log.debug("Credenciais enviadas");
    }

    public boolean aguardarAreaLogada() {
        try {
            wait.until(ExpectedConditions.or(
                    ExpectedConditions.presenceOfElementLocated(LOGGED_AREA),
                    ExpectedConditions.urlContains("/candidate"),
                    ExpectedConditions.urlContains("minha-conta")));
            log.info("Login confirmado na URL {}", driver.getCurrentUrl());
            return true;
        } catch (RuntimeException ex) {
            // Último recurso: se saiu da tela de login, consideramos logado
            boolean saiuDoLogin = !urlContainsAny("login.infojobs");
            log.warn("Não foi possível confirmar a área logada (url atual: {}). saindoDoLogin={}",
                    driver.getCurrentUrl(), saiuDoLogin);
            return saiuDoLogin;
        }
    }

    public void fecharCookies() {
        if (isPresent(COOKIE_POPUP)) {
            removeElementById("didomi-popup");
            pause(Duration.ofMillis(500));
        }
    }

    public void fecharModalPremium() {
        By[] modais = {
                By.xpath("//button[contains(., 'Agora não') or contains(., 'Fechar')]"),
                By.cssSelector("[class*='modal'] [class*='close']")
        };
        for (By modal : modais) {
            try {
                WebElement button = shortWait.until(ExpectedConditions.elementToBeClickable(modal));
                clickJs(button);
                log.debug("Modal fechado");
                return;
            } catch (RuntimeException ignored) {
                // tenta o próximo
            }
        }
        log.debug("Nenhum modal para fechar");
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        int at = email.indexOf('@');
        String user = email.substring(0, Math.min(2, at));
        return user + "***" + email.substring(at);
    }
}
