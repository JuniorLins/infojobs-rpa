package com.rpa.infojobs.service;

import com.rpa.infojobs.dto.response.PageResponse;
import com.rpa.infojobs.dto.response.VagaResponse;
import com.rpa.infojobs.model.Vaga;
import com.rpa.infojobs.repository.VagaRepository;
import com.rpa.infojobs.repository.VagaSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VagaService {

    /** Campos pelos quais a API aceita ordenar (evita 500 por parâmetro arbitrário). */
    private static final Set<String> CAMPOS_ORDENAVEIS = Set.of(
            "dataCaptura", "titulo", "empresa", "status", "dataPublicacao", "candidaturaRealizada");

    private static final String ORDENACAO_PADRAO = "dataCaptura";
    private static final int TAMANHO_MAXIMO = 100;

    private final VagaRepository vagaRepository;

    @Transactional(readOnly = true)
    public PageResponse<VagaResponse> listar(UUID userId,
                                             Vaga.StatusVaga status,
                                             String empresa,
                                             String titulo,
                                             Boolean candidatura,
                                             LocalDateTime dataInicio,
                                             int page,
                                             int size,
                                             String sortBy,
                                             String direction) {

        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                normalizarTamanho(size),
                resolverOrdenacao(sortBy, direction));

        Specification<Vaga> spec = Specification
                .where(VagaSpecification.byUser(userId))
                .and(VagaSpecification.byStatus(status))
                .and(VagaSpecification.byEmpresa(empresa))
                .and(VagaSpecification.byTitulo(titulo))
                .and(VagaSpecification.byCandidatura(candidatura))
                .and(VagaSpecification.capturedAfter(dataInicio));

        Page<Vaga> resultado = vagaRepository.findAll(spec, pageable);
        return PageResponse.from(resultado, VagaResponse::from);
    }

    @Transactional(readOnly = true)
    public long countByUser(UUID userId) {
        return vagaRepository.countByUser_Id(userId);
    }

    @Transactional(readOnly = true)
    public long countCandidaturas(UUID userId) {
        return vagaRepository.countByUser_IdAndCandidaturaRealizadaTrue(userId);
    }

    private int normalizarTamanho(int size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, TAMANHO_MAXIMO);
    }

    private Sort resolverOrdenacao(String sortBy, String direction) {
        String campo = (sortBy == null || !CAMPOS_ORDENAVEIS.contains(sortBy)) ? ORDENACAO_PADRAO : sortBy;
        Sort.Direction sentido = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(sentido, campo);
    }
}
