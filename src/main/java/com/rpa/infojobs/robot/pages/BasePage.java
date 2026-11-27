package com.rpa.infojobs.robot.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Base das page objects do robô.
 *
 * Não é mais um bean Spring: cada execução cria as páginas com o driver
 * daquela sessão. Isso elimina o estado compartilhado entre execuções.
 */
public abstract class BasePage {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    protected final WebDriver driver;
    protected final WebDriverWait wait;
    protected final WebDriverWait shortWait;

    protected BasePage(WebDriver driver, Duration elementTimeout, Duration shortTimeout) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, elementTimeout);
        this.shortWait = new WebDriverWait(driver, shortTimeout);
    }

    /** Espera a primeira ocorrência visível entre os seletores informados. */
    protected WebElement waitFirstVisible(By... selectors) {
        return wait.until(currentDriver -> {
            for (By selector : selectors) {
                List<WebElement> found = currentDriver.findElements(selector);
                for (WebElement element : found) {
                    if (element.isDisplayed()) {
                        return element;
                    }
                }
            }
            return null;
        });
    }

    /** Espera sem estourar exceção: devolve Optional vazio em caso de timeout. */
    protected Optional<WebElement> waitFirstVisibleQuietly(By... selectors) {
        try {
            return Optional.ofNullable(waitFirstVisible(selectors));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    protected Optional<WebElement> findQuietly(By selector) {
        try {
            return Optional.of(driver.findElement(selector));
        } catch (NoSuchElementException ex) {
            return Optional.empty();
        }
    }

    protected boolean isPresent(By selector) {
        return !driver.findElements(selector).isEmpty();
    }

    protected void waitFor(ExpectedCondition<?> condition) {
        wait.until(condition);
    }

    /** Clique via JavaScript: contorna elementos cobertos por overlay. */
    protected void clickJs(WebElement element) {
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", element);
        ((JavascriptExecutor) driver).executeScript("arguments[0].click();", element);
    }

    protected String textOf(WebElement element) {
        try {
            return element.getText() == null ? "" : element.getText().trim();
        } catch (RuntimeException ex) {
            return "";
        }
    }

    protected String textOrDefault(By[] selectors, String fallback) {
        for (By selector : selectors) {
            Optional<WebElement> element = findQuietly(selector);
            if (element.isPresent()) {
                String text = textOf(element.get());
                if (!text.isBlank()) {
                    return text;
                }
            }
        }
        return fallback;
    }

    /** Remove um overlay (cookies/modal) pelo id, sem falhar se não existir. */
    protected void removeElementById(String id) {
        try {
            ((JavascriptExecutor) driver)
                    .executeScript("var el = document.getElementById(arguments[0]); if (el) el.remove();", id);
        } catch (RuntimeException ex) {
            log.debug("Não foi possível remover #{}: {}", id, ex.getMessage());
        }
    }

    /**
     * Pausa curta e explícita. Usada apenas onde o site não oferece um
     * evento observável (ex.: transição de modal animado).
     */
    protected void pause(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.debug("Pausa interrompida");
        }
    }

    public String currentUrl() {
        return driver.getCurrentUrl();
    }

    protected boolean urlContainsAny(String... fragments) {
        String url = driver.getCurrentUrl().toLowerCase();
        for (String fragment : fragments) {
            if (url.contains(fragment.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    protected boolean pageHasText(String text) {
        return isPresent(By.xpath("//*[contains(., " + xpathLiteral(text) + ")]"));
    }

    /** Escapa uma string para uso seguro em expressão XPath. */
    protected String xpathLiteral(String value) {
        if (!value.contains("'")) {
            return "'" + value + "'";
        }
        if (!value.contains("\"")) {
            return "\"" + value + "\"";
        }
        return "concat('" + value.replace("'", "',\"'\",'") + "')";
    }
}
