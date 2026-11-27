package com.rpa.infojobs.robot;

import com.rpa.infojobs.config.RobotProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Salva um print da tela quando algo dá errado.
 *
 * Em RPA, "deu erro" sem imagem é quase impossível de diagnosticar: o DOM
 * muda, a página cai, aparece um modal. O print vai para um diretório
 * montado como volume no Docker.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ScreenshotService {

    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final RobotProperties properties;

    public Optional<Path> capture(WebDriver driver, String label) {
        if (!properties.isScreenshotOnError() || !(driver instanceof TakesScreenshot screenshotCapable)) {
            return Optional.empty();
        }

        try {
            Path directory = Path.of(properties.getScreenshotsDir());
            Files.createDirectories(directory);

            Path temporary = screenshotCapable.getScreenshotAs(OutputType.FILE).toPath();
            String fileName = "%s-%s.png".formatted(LocalDateTime.now().format(FILE_STAMP), sanitize(label));
            Path target = directory.resolve(fileName);

            Files.copy(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Screenshot salvo em {}", target.toAbsolutePath());
            return Optional.of(target);
        } catch (Exception ex) {
            // Nunca deixar o print derrubar a execução
            log.warn("Não foi possível salvar o screenshot: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private String sanitize(String label) {
        if (label == null || label.isBlank()) {
            return "erro";
        }
        return label.toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }
}
