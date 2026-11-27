# Deploy no Ubuntu (Docker + PostgreSQL + Nginx)

Guia testado para **Ubuntu 22.04 / 24.04 LTS**. Tempo estimado: 30–40 min.

---

## 1. Preparar o servidor

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y ca-certificates curl gnupg git ufw unattended-upgrades
```

Crie um usuário para a aplicação (não rode nada como `root`):

```bash
sudo adduser --disabled-password --gecos "" rpa
sudo usermod -aG sudo rpa
sudo su - rpa
```

### Docker Engine + Compose

```bash
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
newgrp docker
docker --version && docker compose version
```

## 2. Firewall

```bash
sudo ufw default deny incoming
sudo ufw default allow outgoing
sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw enable
sudo ufw status
```

O Postgres **não** é publicado (`ports` ausente no compose) — só é acessível
pela rede interna do Docker. Para administrar, use túnel SSH:

```bash
ssh -L 5432:127.0.0.1:5432 rpa@servidor
# e no compose-dev: docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d postgres
```

## 3. Código e configuração

```bash
mkdir -p /opt && cd /opt
git clone <seu-repo> infojobs-rpa   # ou copie a pasta do projeto
cd infojobs-rpa

cp .env.example .env
chmod 600 .env

# gere os segredos
echo "JWT_SECRET=$(openssl rand -base64 48)"
echo "INFOJOBS_AES_KEY=$(openssl rand -hex 16)"
echo "POSTGRES_PASSWORD=$(openssl rand -base64 24)"
```

Edite o `.env`:

```dotenv
POSTGRES_DB=infojobs_rpa
POSTGRES_USER=infojobs_user
POSTGRES_PASSWORD=<gerado acima>
JWT_SECRET=<gerado acima>
INFOJOBS_AES_KEY=<gerado acima>          # 32 caracteres exatos
HTTP_PORT=80
TZ=America/Sao_Paulo
SELENIUM_REMOTE_URL=http://selenium:4444/wd/hub
SEED_ENABLED=true
SEED_ADMIN_EMAIL=voce@seudominio.com
SEED_ADMIN_PASSWORD=<senha forte, >= 12 caracteres>
SEED_INFOJOBS_EMAIL=<seu e-mail do InfoJobs>
SEED_INFOJOBS_PASSWORD=<senha do InfoJobs>
```

> ⚠️ `INFOJOBS_AES_KEY` **não pode ser trocada depois** sem re-criptografar as
> senhas do InfoJobs. Guarde-a no cofre de segredos. Se perder, use
> `PasswordResetTool` para regravar as credenciais.

## 4. Primeira subida

```bash
docker compose up -d --build
docker compose ps
docker compose logs -f app
```

Espere `Started InfojobsApplication` e `Seed: usuário ADMIN criado`.

Verifique:

```bash
curl -s http://localhost/actuator/health | jq   # via container app
curl -s -o /dev/null -w "%{http_code}\n" http://localhost/   # 200
```

**Depois do primeiro login, desligue o seed:**

```bash
sed -i 's/^SEED_ENABLED=.*/SEED_ENABLED=false/' .env
docker compose up -d app
```

## 5. HTTPS (recomendado)

O Nginx do container escuta em HTTP. Coloque um proxy TLS na frente — a forma
mais simples é o Caddy:

```bash
sudo apt install -y debian-keyring debian-archive-keyring apt-transport-https
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' \
  | sudo gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' \
  | sudo tee /etc/apt/sources.list.d/caddy-stable.list
sudo apt update && sudo apt install -y caddy
```

`/etc/caddy/Caddyfile`:

```caddy
rpa.seudominio.com {
    encode gzip
    reverse_proxy 127.0.0.1:80
}
```

```bash
sudo systemctl reload caddy
```

Com TLS na frente, mude `HTTP_PORT=8080` no `.env` (o Nginx do container deixa
de ficar exposto na 80) e ajuste o proxy para `127.0.0.1:8080`.

## 6. Backup do banco

`/opt/infojobs-rpa/scripts/backup.sh`:

```bash
#!/usr/bin/env bash
set -euo pipefail
cd /opt/infojobs-rpa
source .env
STAMP=$(date +%Y%m%d-%H%M%S)
mkdir -p backups
docker compose exec -T postgres pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
  | gzip > "backups/infojobs-$STAMP.sql.gz"
# mantém 14 dias
find backups -name 'infojobs-*.sql.gz' -mtime +14 -delete
```

```bash
chmod +x scripts/backup.sh
# cron diário às 03:15
( crontab -l 2>/dev/null; echo "15 3 * * * /opt/infojobs-rpa/scripts/backup.sh >> /var/log/infojobs-backup.log 2>&1" ) | crontab -
```

Restauração:

```bash
gunzip -c backups/infojobs-AAAAMMDD-HHMMSS.sql.gz \
  | docker compose exec -T postgres psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"
```

## 7. Atualização da aplicação

```bash
cd /opt/infojobs-rpa
git pull
docker compose build app frontend
docker compose up -d app frontend
docker image prune -f
```

Se o schema mudou (nova coluna/índice), rode a migração correspondente em
`db/migrations/` **antes** de subir, ou mantenha `JPA_DDL_AUTO=update`.

## 8. Operação

```bash
docker compose ps                       # status/health
docker compose logs -f app              # API + robô
docker compose logs -f selenium         # navegador
docker stats                            # CPU/RAM
docker compose exec postgres psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c '\dt'
ls -la screenshots/                     # prints das falhas do robô
```

Agendamento: o robô roda conforme `ROBOT_CRON` (padrão 08h, 12h e 18h no fuso
`ROBOT_TIMEZONE`). Execuções manuais pelo painel continuam disponíveis.

## 9. Checklist de segurança

- [ ] `.env` com `chmod 600` e fora do Git
- [ ] `SEED_ENABLED=false` após criar o admin
- [ ] senha do admin forte e única (não `admin123`)
- [ ] Postgres sem porta publicada
- [ ] HTTPS ativo (Caddy/certbot)
- [ ] `ufw` habilitado, só 22/80/443
- [ ] backup diário testado (restaurar em banco temporário)
- [ ] `unattended-upgrades` ativo para patches de segurança
- [ ] limite de memória do servidor monitorado (Chrome + JVM)

## 10. Problemas comuns

| Sintoma | Causa | Solução |
|---|---|---|
| `app` reiniciando em loop | `.env` incompleto (JWT/AES) | `docker compose logs app` mostra a variável faltante |
| `unhealthy` no app | readiness ainda não passou | aguarde `start_period` (90 s) ou veja logs |
| `trust authentication failed` | senha do banco mudou | recrie o volume **ou** altere a senha no Postgres |
| container sem memória | limites do host | `free -h`, `docker stats`; reduza `ROBOT_MAX_VAGAS` |
| Chrome com crash | `/dev/shm` | mantenha `shm_size: 2gb` |
| 502 no frontend | API não subiu | `depends_on: service_healthy` segura, mas confira o log da API |
