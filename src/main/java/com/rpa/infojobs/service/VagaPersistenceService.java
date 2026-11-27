package com.rpa.infojobs.service;

import com.rpa.infojobs.model.Vaga;
import com.rpa.infojobs.repository.UserRepository;
import com.rpa.infojobs.repository.VagaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Persistência das vagas com garantia de idempotência.
 *
 * A checagem "já existe?" e o insert acontecem na mesma transação, e o banco
 * ainda tem a constraint única (user_id, url) como última linha de defesa.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VagaPersistenceService {

    private final VagaRepository vagaRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public boolean jaProcessada(UUID userId, String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        return vagaRepository.existsByUser_IdAndUrl(userId, url.trim());
    }

    /**
     * @return a vaga salva, ou vazio se ela já existia
     * @throws org.springframework.dao.DataIntegrityViolationException em corrida
     *         (constraint única) — o robô trata isso como "já processada"
     */
    @Transactional
    public Optional<Vaga> registrar(Vaga vaga, UUID userId) {
        String url = vaga.getUrl() == null ? null : vaga.getUrl().trim();
        if (url == null || url.isBlank()) {
            log.warn("Vaga sem URL descartada: {}", vaga.getTitulo());
            return Optional.empty();
        }
        vaga.setUrl(url);

        if (vagaRepository.existsByUser_IdAndUrl(userId, url)) {
            log.info("Vaga já registrada para este usuário, ignorando: {}", vaga.getTitulo());
            return Optional.empty();
        }

        vaga.setUser(userRepository.getReferenceById(userId));
        Vaga saved = vagaRepository.save(vaga);
        log.info("Vaga registrada: id={} | {} | {} | status={}",
                saved.getId(), saved.getTitulo(), saved.getEmpresa(), saved.getStatus());
        return Optional.of(saved);
    }
}
