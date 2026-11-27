package com.rpa.infojobs.dto.response;

import com.rpa.infojobs.model.Vaga;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record VagaResponse(
        UUID id,
        String titulo,
        String empresa,
        String localizacao,
        String salario,
        LocalDate dataPublicacao,
        String url,
        Vaga.StatusVaga status,
        boolean candidaturaRealizada,
        LocalDateTime dataCaptura
) {

    public static VagaResponse from(Vaga vaga) {
        return new VagaResponse(
                vaga.getId(),
                vaga.getTitulo(),
                vaga.getEmpresa(),
                vaga.getLocalizacao(),
                vaga.getSalario(),
                vaga.getDataPublicacao(),
                vaga.getUrl(),
                vaga.getStatus(),
                vaga.isCandidaturaRealizada(),
                vaga.getDataCaptura()
        );
    }
}
