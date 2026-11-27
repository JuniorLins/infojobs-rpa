package com.rpa.infojobs.controller;

import com.rpa.infojobs.dto.response.PageResponse;
import com.rpa.infojobs.dto.response.VagaResponse;
import com.rpa.infojobs.model.User;
import com.rpa.infojobs.model.Vaga;
import com.rpa.infojobs.service.VagaService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * Listagem das vagas do usuário autenticado.
 * O id do usuário vem do token — nunca de um parâmetro da requisição.
 */
@RestController
@RequestMapping("/api/vagas")
@RequiredArgsConstructor
public class VagaController {

    private final VagaService vagaService;

    @GetMapping
    public ResponseEntity<PageResponse<VagaResponse>> listar(
            @AuthenticationPrincipal User usuario,
            @RequestParam(required = false) Vaga.StatusVaga status,
            @RequestParam(required = false) String empresa,
            @RequestParam(required = false) String titulo,
            @RequestParam(required = false) Boolean candidatura,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dataInicio,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "dataCaptura") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        return ResponseEntity.ok(vagaService.listar(
                usuario.getId(), status, empresa, titulo, candidatura,
                dataInicio, page, size, sortBy, direction));
    }
}
