package com.rpa.infojobs.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Vaga capturada pelo robô.
 *
 * A unicidade (usuário, url) é garantida no banco — é o que torna a
 * execução idempotente: rodar o robô duas vezes não duplica candidaturas.
 */
@Entity
@Table(
        name = "vagas",
        uniqueConstraints = @UniqueConstraint(name = "uk_vagas_user_url", columnNames = {"user_id", "url"}),
        indexes = {
                @Index(name = "idx_vagas_user_captura", columnList = "user_id, data_captura"),
                @Index(name = "idx_vagas_user_status", columnList = "user_id, status")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(onlyExplicitlyIncluded = true)
public class Vaga {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @jakarta.persistence.ForeignKey(name = "fk_vagas_user"))
    private User user;

    @Column(name = "titulo", nullable = false, length = 300)
    @ToString.Include
    private String titulo;

    @Column(name = "empresa", nullable = false, length = 200)
    private String empresa;

    @Column(name = "localizacao", length = 200)
    private String localizacao;

    @Column(name = "salario", length = 120)
    private String salario;

    @Column(name = "descricao", columnDefinition = "text")
    private String descricao;

    @Column(name = "data_publicacao")
    private LocalDate dataPublicacao;

    @Column(name = "url", nullable = false, length = 512)
    private String url;

    @Column(name = "data_captura", nullable = false, updatable = false)
    private LocalDateTime dataCaptura;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private StatusVaga status = StatusVaga.PENDENTE;

    @Column(name = "candidatura_realizada", nullable = false)
    @Builder.Default
    private boolean candidaturaRealizada = false;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void prePersist() {
        if (dataCaptura == null) {
            dataCaptura = LocalDateTime.now();
        }
        if (status == null) {
            status = StatusVaga.PENDENTE;
        }
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Vaga vaga)) {
            return false;
        }
        return id != null && id.equals(vaga.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    public enum StatusVaga {
        /** Capturada, candidatura não tentada ou não confirmada. */
        PENDENTE,
        /** Dados extraídos e processados, sem candidatura. */
        PROCESSADA,
        /** Candidatura enviada e confirmada pelo site. */
        CANDIDATADA,
        /** Falha ao processar/candidatar. */
        ERRO
    }
}
