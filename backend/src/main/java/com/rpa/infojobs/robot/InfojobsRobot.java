package com.rpa.infojobs.robot;

import com.rpa.infojobs.config.BuscaProperties;
import com.rpa.infojobs.config.RobotProperties;
import com.rpa.infojobs.exception.BusinessException;
import com.rpa.infojobs.exception.ResourceNotFoundException;
import com.rpa.infojobs.exception.RobotExecutionException;
import com.rpa.infojobs.model.User;
import com.rpa.infojobs.model.Vaga;
import com.rpa.infojobs.repository.UserRepository;
import com.rpa.infojobs.robot.pages.CandidaturaResultado;
import com.rpa.infojobs.robot.pages.JobDetailsPage;
import com.rpa.infojobs.robot.pages.LoginPage;
import com.rpa.infojobs.robot.pages.SearchPage;
import com.rpa.infojobs.security.AesEncryptionService;
import com.rpa.infojobs.service.UserService;
import com.rpa.infojobs.service.VagaPersistenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.WebDriver;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Orquestra uma execução completa do RPA: login, busca, extração e
 * candidatura.
 *
 * Sem estado mutável de instância: as credenciais e o driver vivem apenas
 * no escopo do método {@link #executar(RobotExecution)}. Isso torna seguro
 * o uso por várias threads (o controle de concorrência fica no RobotService).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InfojobsRobot {

    private final UserRepository userRepository;
    private final AesEncryptionService aesEncryptionService;
    private final UserService userService;
    private final SeleniumDriverFactory driverFactory;
    private final ScreenshotService screenshotService;
    private final VagaPersistenceService vagaPersistenceService;
    private final BuscaProperties buscaProperties;
    private final RobotProperties robotProperties;

    public void executar(RobotExecution execution) {
        UUID userId = execution.userId();
        User user = carregarUsuario(userId);

        execution.step("PREPARANDO CREDENCIAIS");
        String senhaInfojobs = aesEncryptionService.decrypt(user.getInfojobsPassword());
        if (aesEncryptionService.isLegacy(user.getInfojobsPassword())) {
            // Migra a credencial do formato antigo (ECB) para AES-GCM
            userService.regravarCredencialCifrada(userId, senhaInfojobs);
        }

        execution.step("ABRINDO NAVEGADOR");
        WebDriver driver = driverFactory.create();

        try {
            LoginPage loginPage = new LoginPage(driver,
                    robotProperties.getElementTimeout(), robotProperties.getShortTimeout());

            execution.step("LOGIN");
            if (!loginPage.fazerLogin(user.getInfojobsEmail(), senhaInfojobs)) {
                throw new RobotExecutionException(
                        "Falha no login do InfoJobs. Verifique e-mail/senha do usuário e se a conta não está bloqueada.");
            }
            log.info("Login realizado com sucesso");

            SearchPage searchPage = new SearchPage(driver,
                    robotProperties.getElementTimeout(), robotProperties.getShortTimeout(),
                    buscaProperties, robotProperties.getMaxVagasPorExecucao());

            execution.step("BUSCANDO VAGAS");
            List<String> urls = searchPage.buscarVagas();
            if (urls.isEmpty()) {
                log.warn("Nenhuma vaga encontrada para os termos configurados");
                return;
            }

            JobDetailsPage detailsPage = new JobDetailsPage(driver,
                    robotProperties.getElementTimeout(), robotProperties.getShortTimeout());

            int total = urls.size();
            for (int index = 0; index < total; index++) {
                if (Thread.currentThread().isInterrupted()) {
                    log.warn("Execução interrompida; encerrando no item {}/{}", index + 1, total);
                    break;
                }

                execution.step("VAGA %d/%d".formatted(index + 1, total));
                processarVaga(driver, searchPage, detailsPage, urls.get(index), user, execution);

                if (index < total - 1) {
                    pausar(robotProperties.getDelayEntreVagas());
                }
            }

            log.info("Execução finalizada: {} vaga(s) capturada(s), {} candidatura(s) confirmada(s)",
                    execution.vagasCapturadas(), execution.candidaturasEnviadas());
        } catch (RuntimeException ex) {
            screenshotService.capture(driver, "falha-execucao");
            throw ex;
        } finally {
            encerrar(driver);
        }
    }

    private void processarVaga(WebDriver driver,
                               SearchPage searchPage,
                               JobDetailsPage detailsPage,
                               String url,
                               User user,
                               RobotExecution execution) {
        try {
            if (vagaPersistenceService.jaProcessada(user.getId(), url)) {
                log.info("Vaga já processada anteriormente, pulando: {}", url);
                return;
            }

            searchPage.abrirVaga(url);
            if (!detailsPage.aguardarCarregamento()) {
                log.warn("Página da vaga não carregou, pulando: {}", url);
                return;
            }

            Vaga vaga = detailsPage.extrairDados(driver.getCurrentUrl());
            log.info("Vaga: {} | {}", vaga.getTitulo(), vaga.getEmpresa());

            CandidaturaResultado resultado = detailsPage.candidatar();
            vaga.setCandidaturaRealizada(resultado.candidaturaEfetivada());
            vaga.setStatus(mapearStatus(resultado));

            if (resultado.candidaturaEfetivada()) {
                execution.candidaturaEnviada();
                log.info("Candidatura efetivada: {}", vaga.getTitulo());
            } else {
                log.info("Vaga registrada sem candidatura ({}): {}", resultado, vaga.getTitulo());
            }

            vagaPersistenceService.registrar(vaga, user.getId());
            execution.vagaCapturada();

        } catch (DataIntegrityViolationException ex) {
            // Corrida com outra execução: a constraint única fez o trabalho
            log.info("Vaga já registrada (concorrência): {}", url);
        } catch (RuntimeException ex) {
            log.error("Falha ao processar a vaga {}: {}", url, ex.getMessage());
            screenshotService.capture(driver, "vaga-" + Math.abs(url.hashCode()));
        }
    }

    private Vaga.StatusVaga mapearStatus(CandidaturaResultado resultado) {
        return switch (resultado) {
            case ENVIADA, JA_CANDIDATADA -> Vaga.StatusVaga.CANDIDATADA;
            case BOTAO_NAO_ENCONTRADO, NAO_CONFIRMADA -> Vaga.StatusVaga.PENDENTE;
            case ERRO -> Vaga.StatusVaga.ERRO;
        };
    }

    private User carregarUsuario(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado: " + userId));
        if (!user.isActive()) {
            throw new BusinessException("Usuário inativo; execução cancelada: " + userId);
        }
        return user;
    }

    private void encerrar(WebDriver driver) {
        try {
            driver.quit();
            log.info("Sessão do navegador encerrada");
        } catch (RuntimeException ex) {
            log.warn("Erro ao encerrar o navegador: {}", ex.getMessage());
        }
    }

    private void pausar(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
