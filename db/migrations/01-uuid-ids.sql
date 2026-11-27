-- =============================================================================
-- MIGRAÇÃO OPCIONAL: ids em varchar -> uuid
--
-- Use SOMENTE se o seu banco atual foi criado pela versão antiga do projeto
-- (quando User.id e Vaga.userId eram String/varchar). A versão nova usa uuid.
--
-- ANTES DE RODAR:
--   docker compose exec postgres pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
--     > backup-antes-da-migracao.sql
--
-- Depois reinicie a API com JPA_DDL_AUTO=update para o Hibernate ajustar o resto.
-- =============================================================================

BEGIN;

-- 1) Backup das tabelas
CREATE TABLE IF NOT EXISTS users_backup_uuidmigration AS SELECT * FROM users;
CREATE TABLE IF NOT EXISTS vagas_backup_uuidmigration AS SELECT * FROM vagas;

-- 2) Remove constraints que impedem a troca de tipo
ALTER TABLE vagas DROP CONSTRAINT IF EXISTS uk_vagas_user_url;
ALTER TABLE vagas DROP CONSTRAINT IF EXISTS fk_vagas_user;
ALTER TABLE users DROP CONSTRAINT IF EXISTS uk_users_email;

-- 3) Converte as colunas (falha se algum valor não for UUID válido)
ALTER TABLE users ALTER COLUMN id TYPE uuid USING id::uuid;
ALTER TABLE vagas ALTER COLUMN id TYPE uuid USING id::uuid;
ALTER TABLE vagas ALTER COLUMN user_id TYPE uuid USING user_id::uuid;

-- 4) Recria constraints e índices
ALTER TABLE users ADD CONSTRAINT pk_users PRIMARY KEY (id);
ALTER TABLE users ADD CONSTRAINT uk_users_email UNIQUE (email);
CREATE UNIQUE INDEX IF NOT EXISTS uk_users_email_lower ON users (lower(email));

ALTER TABLE vagas ADD CONSTRAINT pk_vagas PRIMARY KEY (id);
ALTER TABLE vagas ADD CONSTRAINT uk_vagas_user_url UNIQUE (user_id, url);
ALTER TABLE vagas
    ADD CONSTRAINT fk_vagas_user FOREIGN KEY (user_id)
    REFERENCES users (id) ON DELETE CASCADE;

CREATE INDEX IF NOT EXISTS idx_vagas_user_captura ON vagas (user_id, data_captura DESC);
CREATE INDEX IF NOT EXISTS idx_vagas_user_status  ON vagas (user_id, status);

-- 5) Mantém apenas uma coluna de data de captura
ALTER TABLE vagas DROP COLUMN IF EXISTS created_at;

COMMIT;

-- Se algo der errado:
-- ROLLBACK; -- dentro da transação
-- ou restaure o backup: psql -f backup-antes-da-migracao.sql
