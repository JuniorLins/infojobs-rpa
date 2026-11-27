package com.rpa.infojobs.service;

import com.rpa.infojobs.model.Vaga;
import com.rpa.infojobs.repository.VagaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VagaServiceTest {

    @Mock
    private VagaRepository vagaRepository;

    @InjectMocks
    private VagaService vagaService;

    @Test
    void ignoraCampoDeOrdenacaoForaDaListaBranca() {
        when(vagaRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        vagaService.listar(UUID.randomUUID(), null, null, null, null, null,
                0, 20, "url; DROP TABLE vagas", "asc");

        Pageable pageable = capturarPageable();
        assertThat(pageable.getSort().getOrderFor("dataCaptura")).isNotNull();
    }

    @Test
    void aceitaCampoDeOrdenacaoPermitido() {
        when(vagaRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        vagaService.listar(UUID.randomUUID(), Vaga.StatusVaga.PENDENTE, "acme", "dev",
                true, null, 2, 50, "empresa", "asc");

        Pageable pageable = capturarPageable();
        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(50);
        assertThat(pageable.getSort().getOrderFor("empresa")).isNotNull();
    }

    @Test
    void limitaTamanhoMaximoDaPagina() {
        when(vagaRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        vagaService.listar(UUID.randomUUID(), null, null, null, null, null,
                0, 5_000, "dataCaptura", "desc");

        assertThat(capturarPageable().getPageSize()).isEqualTo(100);
    }

    @Test
    void corrigePaginaNegativaESizeZero() {
        when(vagaRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        vagaService.listar(UUID.randomUUID(), null, null, null, null, null,
                -5, 0, "titulo", "desc");

        Pageable pageable = capturarPageable();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(20);
    }

    private Pageable capturarPageable() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(vagaRepository).findAll(any(Specification.class), captor.capture());
        return captor.getValue();
    }
}
