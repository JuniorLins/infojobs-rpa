package com.rpa.infojobs.robot.pages;

import com.rpa.infojobs.config.BuscaProperties;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Busca de vagas.
 *
 * Estratégia: entra direto na URL de resultados (mais rápido e estável que
 * preencher o formulário), coleta as URLs dos cards e devolve uma lista.
 * Trabalhar com URLs — em vez de índices de card — resolve o problema de
 * "pular vagas" quando o DOM muda entre um clique e outro.
 */
public class SearchPage extends BasePage {

    private static final By[] CARD_SELECTORS = {
            By.cssSelector("div.js_rowCard"),
            By.cssSelector("div[data-href]"),
            By.cssSelector("article.js_card")
    };

    private static final By NO_RESULTS = By.xpath(
            "//*[contains(text(), 'Nenhuma vaga') or contains(text(), 'não encontramos') "
                    + "or contains(text(), 'Sem resultados')]");

    private static final By COOKIE_POPUP = By.id("didomi-popup");

    private final BuscaProperties buscaProperties;
    private final int maxVagas;

    public SearchPage(WebDriver driver, Duration elementTimeout, Duration shortTimeout,
                      BuscaProperties buscaProperties, int maxVagas) {
        super(driver, elementTimeout, shortTimeout);
        this.buscaProperties = buscaProperties;
        this.maxVagas = maxVagas;
    }

    /**
     * Tenta cada termo configurado, em ordem, até um deles retornar vagas.
     *
     * @return URLs absolutas e únicas das vagas (pode ser vazio)
     */
    public List<String> buscarVagas() {
        for (String termo : buscaProperties.getTermos()) {
            if (termo == null || termo.isBlank()) {
                continue;
            }

            log.info("Buscando vagas com o termo '{}'", termo);
            List<String> urls = buscarTermo(termo);

            if (!urls.isEmpty()) {
                log.info("Termo '{}' retornou {} vaga(s)", termo, urls.size());
                return urls;
            }
            log.info("Termo '{}' não retornou resultados", termo);
        }

        log.warn("Nenhum termo de busca retornou resultados");
        return List.of();
    }

    private List<String> buscarTermo(String termo) {
        String url = "%s/empregos.aspx?palabra=%s&provincia=%s".formatted(
                buscaProperties.getUrlBase(),
                URLEncoder.encode(termo, StandardCharsets.UTF_8),
                buscaProperties.getProvinciaId());

        log.debug("Abrindo {}", url);
        driver.get(url);
        fecharCookies();

        try {
            wait.until(currentDriver -> !coletarUrls().isEmpty() || isPresent(NO_RESULTS));
        } catch (RuntimeException ex) {
            log.debug("Timeout aguardando resultados para '{}'", termo);
        }

        return coletarUrls();
    }

    /** Lê as URLs dos cards visíveis, sem duplicatas. */
    public List<String> coletarUrls() {
        LinkedHashSet<String> urls = new LinkedHashSet<>();

        for (By selector : CARD_SELECTORS) {
            List<WebElement> cards = driver.findElements(selector);
            if (cards.isEmpty()) {
                continue;
            }

            for (WebElement card : cards) {
                String href = hrefFrom(card);
                if (href == null) {
                    continue;
                }
                urls.add(absolutize(href));
                if (urls.size() >= maxVagas) {
                    return new ArrayList<>(urls);
                }
            }

            if (!urls.isEmpty()) {
                break;
            }
        }

        return new ArrayList<>(urls);
    }

    private String hrefFrom(WebElement card) {
        String href = card.getDomAttribute("data-href");
        if (href == null || href.isBlank()) {
            try {
                WebElement link = card.findElement(By.cssSelector("a[href]"));
                href = link.getDomAttribute("href");
            } catch (RuntimeException ignored) {
                // card sem link: ignora
            }
        }
        return (href == null || href.isBlank()) ? null : href;
    }

    private String absolutize(String href) {
        if (href.startsWith("http")) {
            return href;
        }
        String base = buscaProperties.getUrlBase();
        return href.startsWith("/") ? base + href : base + "/" + href;
    }

    public void fecharCookies() {
        if (isPresent(COOKIE_POPUP)) {
            removeElementById("didomi-popup");
            pause(Duration.ofMillis(300));
        }
    }

    public void abrirVaga(String url) {
        driver.get(url);
        fecharCookies();
        waitFor(ExpectedConditions.or(
                ExpectedConditions.presenceOfElementLocated(By.id("VacancyHeader")),
                ExpectedConditions.presenceOfElementLocated(By.tagName("h1"))));
    }
}
