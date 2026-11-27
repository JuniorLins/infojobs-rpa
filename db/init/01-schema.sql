-- =============================================================================
-- Schema inicial (executado automaticamente pelo Postgres na primeira subida,
-- quando o volume postgres_data está vazio).
--
-- Mantido alinhado com as entidades JPA de com.rpa.infojobs.model.
-- Para evoluir o schema, o próximo passo recomendado é adotar Flyway.
-- =============================================================================

CREATE TABLE IF NOT EXISTS users (
    id                uuid          NOT NULL,
    email             varchar(180)  NOT NULL,
    password          varchar(100)  NOT NULL,
    infojobs_email    varchar(180)  NOT NULL,
    infojobs_password varchar(512)  NOT NULL,
    name              varchar(120),
    role              varchar(20)   NOT NULL,
    active            boolean       NOT NULL DEFAULT true,
    created_at        timestamp(6)  NOT NULL,
    last_login        timestamp(6),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
);

-- Busca case-insensitive por e-mail (login)
CREATE UNIQUE INDEX IF NOT EXISTS uk_users_email_lower ON users (lower(email));

CREATE TABLE IF NOT EXISTS vagas (
    id                     uuid          NOT NULL,
    user_id                uuid          NOT NULL,
    titulo                 varchar(300)  NOT NULL,
    empresa                varchar(200)  NOT NULL,
    localizacao            varchar(200),
    salario                varchar(120),
    descricao              text,
    data_publicacao        date,
    url                    varchar(512)  NOT NULL,
    data_captura           timestamp(6)  NOT NULL,
    status                 varchar(20)   NOT NULL,
    candidatura_realizada  boolean       NOT NULL DEFAULT false,
    updated_at             timestamp(6),
    CONSTRAINT pk_vagas PRIMARY KEY (id),
    CONSTRAINT uk_vagas_user_url UNIQUE (user_id, url),
    CONSTRAINT fk_vagas_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_vagas_user_captura ON vagas (user_id, data_captura DESC);
CREATE INDEX IF NOT EXISTS idx_vagas_user_status  ON vagas (user_id, status);
