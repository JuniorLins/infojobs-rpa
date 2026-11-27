package com.rpa.infojobs.robot.pages;

/** Resultado de uma tentativa de candidatura. */
public enum CandidaturaResultado {

    /** Candidatura enviada e confirmada pelo site. */
    ENVIADA(true),

    /** O site informou que já havia candidatura para esta vaga. */
    JA_CANDIDATADA(true),

    /** Não havia botão de candidatura (vaga fechada, externa, etc.). */
    BOTAO_NAO_ENCONTRADO(false),

    /** Clicou, mas não foi possível confirmar. */
    NAO_CONFIRMADA(false),

    /** Erro durante o processo. */
    ERRO(false);

    private final boolean candidaturaEfetivada;

    CandidaturaResultado(boolean candidaturaEfetivada) {
        this.candidaturaEfetivada = candidaturaEfetivada;
    }

    public boolean candidaturaEfetivada() {
        return candidaturaEfetivada;
    }
}
