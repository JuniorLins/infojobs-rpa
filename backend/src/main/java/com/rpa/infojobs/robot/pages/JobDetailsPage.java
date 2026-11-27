package com.rpa.infojobs.robot.pages;

import com.rpa.infojobs.model.Vaga;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Página de detalhe da vaga: extração dos dados e candidatura.
 *
 * Diferença importante em relação à versão anterior: o método
 * {@link #candidatar()} só retorna sucesso quando o site confirma de fato a
 * candidatura. Antes, qualquer clique era contado como "CANDIDATADA".
 */
public class JobDetailsPage extends BasePage {

    private static final By[] TITULO_SELECTORS = {
            By.cssSelector("h2.h3.font-weight-bold.text-body"),
            By.id("VacancyHeader"),
            By.cssSelector("h1"),
            By.cssSelector(".job-title")
    };

    private static final By[] EMPRESA_SELECTORS = {
            By.cssSelector("a.text-body.text-decoration-none"),
            By.cssSelector(".company-name"),
            By.cssSelector("[class*='companyName']")
    };

    private static final By[] LOCALIZACAO_SELECTORS = {
            By.cssSelector(".job-detail-header .location"),
            By.cssSelector("[class*='location']"),
            By.cssSelector("[class*='Location']")
    };

    private static final By[] SALARIO_SELECTORS = {
            By.cssSelector(".salary"),
            By.cssSelector("[class*='salary']")
    };

    private static final By[] DESCRICAO_SELECTORS = {
            By.cssSelector(".job-description"),
            By.cssSelector(".offer-description"),
            By.cssSelector("[class*='description']")
    };

    private static final By[] DATA_SELECTORS = {
            By.cssSelector(".date-published"),
            By.cssSelector("[class*='publication']")
    };

    private static final By[] CANDIDATAR_SELECTORS = {
            By.xpath("//*[@id='VacancyHeader']//a[contains(@class,'btn')]"),
            By.xpath("//button[contains(translate(., 'candidatar', 'CANDIDATAR'), 'CANDIDATAR')]"),
            By.xpath("//a[contains(translate(., 'candidatar', 'CANDIDATAR'), 'CANDIDATAR')]"),
            By.xpath("//span[contains(translate(., 'candidatar', 'CANDIDATAR'), 'CANDIDATAR')]/ancestor::button[1]")
    };

    private static final By CONFIRMACAO = By.xpath(
            "//*[contains(text(), 'Candidatura enviada') or contains(text(), 'candidatura enviada') "
                    + "or contains(text(), 'Candidatura realizada')]");

    private static final By JA_CANDIDATADO = By.xpath(
            "//*[contains(text(), 'já se candidatou') or contains(text(), 'já está candidatado') "
                    + "or contains(text(), 'Candidatura enviada')]");

    public JobDetailsPage(WebDriver driver, Duration elementTimeout, Duration shortTimeout) {
        super(driver, elementTimeout, shortTimeout);
    }

    public boolean aguardarCarregamento() {
        return waitFirstVisibleQuietly(TITULO_SELECTORS).isPresent();
    }

    public Vaga extrairDados(String url) {
        Vaga vaga = new Vaga();
        vaga.setUrl(url);
        vaga.setTitulo(textOrDefault(TITULO_SELECTORS, "Título não informado"));
        vaga.setEmpresa(textOrDefault(EMPRESA_SELECTORS, "Empresa não informada"));
        vaga.setLocalizacao(textOrDefault(LOCALIZACAO_SELECTORS, "Localização não informada"));
        vaga.setSalario(textOrDefault(SALARIO_SELECTORS, "Salário não informado"));
        vaga.setDescricao(textOrDefault(DESCRICAO_SELECTORS, ""));
        vaga.setDataPublicacao(extrairDataPublicacao());
        vaga.setStatus(Vaga.StatusVaga.PENDENTE);
        vaga.setCandidaturaRealizada(false);
        return vaga;
    }

    /**
     * Tenta se candidatar e verifica a confirmação do site.
     */
    public CandidaturaResultado candidatar() {
        if (isPresent(JA_CANDIDATADO)) {
            log.info("Site indica que a candidatura já foi feita para esta vaga");
            return CandidaturaResultado.JA_CANDIDATADA;
        }

        Optional<WebElement> botao = encontrarBotaoCandidatar();
        if (botao.isEmpty()) {
            log.warn("Botão de candidatura não encontrado");
            return CandidaturaResultado.BOTAO_NAO_ENCONTRADO;
        }

        try {
            clickJs(botao.get());
            log.info("Botão de candidatura clicado; aguardando confirmação");
            return aguardarConfirmacao();
        } catch (RuntimeException ex) {
            log.error("Erro ao clicar em candidatar: {}", ex.getMessage());
            return CandidaturaResultado.ERRO;
        }
    }

    private CandidaturaResultado aguardarConfirmacao() {
        try {
            wait.until(currentDriver -> isPresent(CONFIRMACAO) || isPresent(JA_CANDIDATADO)
                    || urlContainsAny("candidatura", "obrigado"));
            return CandidaturaResultado.ENVIADA;
        } catch (RuntimeException ex) {
            log.warn("Candidatura clicada, mas sem confirmação explícita do site");
            return CandidaturaResultado.NAO_CONFIRMADA;
        }
    }

    private Optional<WebElement> encontrarBotaoCandidatar() {
        for (By selector : CANDIDATAR_SELECTORS) {
            try {
                List<WebElement> elements = driver.findElements(selector);
                for (WebElement element : elements) {
                    if (element.isDisplayed() && element.isEnabled()) {
                        return Optional.of(element);
                    }
                }
            } catch (RuntimeException ignored) {
                // tenta o próximo seletor
            }
        }
        return Optional.empty();
    }

    private LocalDate extrairDataPublicacao() {
        for (By selector : DATA_SELECTORS) {
            Optional<WebElement> element = findQuietly(selector);
            if (element.isPresent()) {
                String texto = textOf(element.get());
                if (!texto.isBlank()) {
                    return parseData(texto);
                }
            }
        }
        return LocalDate.now();
    }

    private LocalDate parseData(String texto) {
        String digitos = texto.replaceAll("[^0-9/]", "");
        try {
            if (digitos.contains("/")) {
                return LocalDate.parse(digitos, DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            }
        } catch (RuntimeException ex) {
            log.debug("Data não parseável: '{}'", texto);
        }
        return LocalDate.now();
    }

    /** Rola até o fim da descrição (alguns sites carregam por scroll). */
    public void rolarAteFim() {
        try {
            ((JavascriptExecutor) driver).executeScript("window.scrollTo(0, document.body.scrollHeight);");
            pause(Duration.ofMillis(300));
        } catch (RuntimeException ignored) {
            // não é crítico
        }
    }
}
