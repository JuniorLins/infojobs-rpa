package com.rpa.infojobs.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Parâmetros da busca de vagas. Os termos são tentados em ordem
 * (o primeiro que retornar resultados vence).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.busca")
public class BuscaProperties {

    private List<String> termos = new ArrayList<>(List.of("Programador Jr"));

    private String localizacao = "São Paulo";

    /** Código de província usado pelo InfoJobs (64 = São Paulo/SP). */
    private String provinciaId = "64";

    private String urlBase = "https://www.infojobs.com.br";

    /** Máximo de páginas de resultado por termo. */
    private int maxPaginas = 1;
}
