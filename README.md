# 🤖 InfoJobs RPA

Robô de candidatura automática no InfoJobs + API REST e painel web para
gerenciar usuários, credenciais e o histórico de vagas.

```
┌──────────────┐   HTTP    ┌──────────────┐   JDBC    ┌────────────┐
│   Angular    │ ────────► │ Spring Boot  │ ────────► │ PostgreSQL │
│  (Nginx 80)  │  /api/*   │   (8080)     │           │   (5432)   │
└──────────────┘           └──────┬───────┘           └────────────┘
                                  │ RemoteWebDriver
                           ┌──────▼───────┐
                           │ Selenium Grid│  Chrome headless
                           │   (4444)     │  /dev/shm 2 GB
                           └──────────────┘
```

**Stack:** Java 17 · Spring Boot 3.3.5 · Spring Security + JWT · Spring Data JPA ·
PostgreSQL 15 · Selenium 4.37 · Angular 22 (standalone + signals) · Nginx · Docker.

---

## Sumário

- [Funcionalidades](#funcionalidades)
- [Como rodar](#como-rodar)
- [Variáveis de ambiente](#variáveis-de-ambiente)
- [API REST](#api-rest)
- [Estrutura do projeto](#estrutura-do-projeto)
- [Testes](#testes)
- [Decisões de arquitetura](#decisões-de-arquitetura)
- [Troubleshooting](#troubleshooting)

---

## Funcionalidades

- Login no InfoJobs e busca de vagas com termos de fallback.
- Extração de título, empresa, localização, salário, descrição e data.
- Candidatura automática **com confirmação do site** (só marca `CANDIDATADA`
  quando o InfoJobs confirma).
- Idempotência: rodar o robô duas vezes não duplica vaga nem candidatura
  (chave única `(user_id, url)` no banco).
- Execução manual (painel/API), agendada (cron) ou no boot.
- Gestão de usuários (ADMIN/CANDIDATE) com JWT stateless.
- Senhas do sistema em BCrypt; senhas do InfoJobs em AES-256-GCM.
- Screenshot automático em caso de falha do robô.
- Health checks de liveness/readiness (`/actuator/health`).

---

## Como rodar

### Produção (Docker Compose)

```bash
cp .env.example .env
# gere os segredos:
#   openssl rand -base64 48   -> JWT_SECRET
#   openssl rand -hex 16      -> INFOJOBS_AES_KEY
#   openssl rand -base64 24   -> POSTGRES_PASSWORD
$EDITOR .env

docker compose up -d --build
docker compose ps
```

Acesse `http://localhost` (ou a porta definida em `HTTP_PORT`).

Na **primeira** subida, para criar o usuário ADMIN:

```bash
# no .env: SEED_ENABLED=true, SEED_ADMIN_EMAIL, SEED_ADMIN_PASSWORD, SEED_INFOJOBS_*
docker compose up -d app
docker compose logs -f app | grep -i seed
# depois volte SEED_ENABLED=false e recrie o container
docker compose up -d app
```

Passo a passo completo do servidor Ubuntu: [docs/DEPLOY-UBUNTU.md](docs/DEPLOY-UBUNTU.md).

### Desenvolvimento local

```bash
# 1) só o banco
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d postgres adminer

# 2) backend (perfil dev: usa segredos de desenvolvimento e H2? não — usa o Postgres)
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
# API em http://localhost:8080

# 3) frontend
cd frontend
npm ci
npm start          # http://localhost:4200 — /api é proxiado para :8080
```

> O proxy de desenvolvimento está em `frontend/proxy.conf.json` e já está
> configurado no `angular.json` (target `serve`).

---

## Variáveis de ambiente

| Variável | Obrigatória | Descrição |
|---|---|---|
| `POSTGRES_DB` | sim | nome do banco |
| `POSTGRES_USER` | sim | usuário do banco |
| `POSTGRES_PASSWORD` | sim | senha do banco |
| `JWT_SECRET` | **sim** | Base64 com ≥ 32 bytes (`openssl rand -base64 48`) |
| `INFOJOBS_AES_KEY` | **sim** | exatamente 32 caracteres (`openssl rand -hex 16`) |
| `JWT_EXPIRATION` | não | validade do token (ISO-8601, padrão `PT8H`) |
| `SELENIUM_REMOTE_URL` | não | ex. `http://selenium:4444/wd/hub`; vazio = Chrome local |
| `ROBOT_CRON` | não | cron do agendador (padrão `0 0 8,12,18 * * *`) |
| `ROBOT_TIMEZONE` | não | fuso do cron (padrão `America/Sao_Paulo`) |
| `ROBOT_MAX_VAGAS` | não | teto de vagas por execução (padrão `20`) |
| `ROBOT_SCREENSHOT_ON_ERROR` | não | salva print quando falha (padrão `true`) |
| `ROBOT_AUTO_START` | não | roda o robô no boot (padrão `false`) |
| `ROBOT_AUTO_START_USER_EMAIL` | não | usuário do auto-start |
| `SEED_ENABLED` | não | cria ADMIN inicial (padrão `false`) |
| `CORS_ALLOWED_ORIGINS` | não | origens separadas por vírgula; vazio em produção |
| `HTTP_PORT` | não | porta pública do frontend (padrão `80`) |

A aplicação **falha no boot** com mensagem explícita se `JWT_SECRET` ou
`INFOJOBS_AES_KEY` estiverem ausentes/inválidos — de propósito.

---

## API REST

Todas as rotas exigem `Authorization: Bearer <token>`, exceto `/api/auth/**`
e `/actuator/health*`.

| Método | Rota | Perfil | Descrição |
|---|---|---|---|
| POST | `/api/auth/login` | público | retorna JWT |
| GET | `/api/profile/me` | autenticado | dados do usuário logado |
| POST | `/api/users` | ADMIN | cria usuário |
| GET | `/api/users` | ADMIN | lista usuários |
| GET | `/api/users/{id}` | ADMIN | detalhe |
| DELETE | `/api/users/{id}` | ADMIN | remove |
| GET | `/api/vagas` | autenticado | lista paginada/filtrada |
| GET | `/api/dashboard/summary` | autenticado | contadores + status do robô |
| POST | `/api/robot/executar` | autenticado | dispara o robô (202) |
| POST | `/api/robot/executar/{userId}` | ADMIN | dispara para outro usuário |
| GET | `/api/robot/status` | autenticado | estado da execução |
| GET | `/actuator/health` | público | health check |

Exemplos:

```bash
TOKEN=$(curl -s -X POST http://localhost/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@seudominio.com","password":"SuaSenhaForte"}' | jq -r .token)

curl -s http://localhost/api/vagas?page=0&size=10&sortBy=dataCaptura&direction=desc \
  -H "Authorization: Bearer $TOKEN" | jq

curl -s -X POST http://localhost/api/robot/executar -H "Authorization: Bearer $TOKEN" | jq
```

Erros seguem um formato único:

```json
{
  "timestamp": "2025-11-27T17:40:12.331Z",
  "status": 409,
  "error": "Conflict",
  "code": "ROBOT_BUSY",
  "message": "Já existe uma execução do robô em andamento. Aguarde o término.",
  "path": "/api/robot/executar",
  "traceId": "9f3c1a2b"
}
```

---

## Estrutura do projeto

```
.
├── backend/
│   ├── src/main/java/com/rpa/infojobs/
│   │   ├── config/       # properties, security, CORS, executor, seed
│   │   ├── controller/   # endpoints REST
│   │   ├── dto/          # request/response (records)
│   │   ├── exception/    # exceções de domínio
│   │   ├── model/        # entidades JPA
│   │   ├── repository/   # Spring Data + specifications
│   │   ├── robot/        # orquestração, driver factory, page objects
│   │   ├── scheduler/    # execução agendada
│   │   ├── security/     # JWT, AES-GCM, filtro
│   │   ├── service/      # regras de negócio
│   │   ├── tools/        # CLI de manutenção (reset de senha)
│   │   └── web/          # tratamento global de erros, 401/403 JSON
│   ├── src/main/resources/  # application.yml + perfis dev/prod
│   └── Dockerfile
├── frontend/
│   └── src/app/
│       ├── core/         # models, services, guards, interceptors
│       └── features/     # login, dashboard, vagas
├── db/
│   ├── init/             # schema inicial (primeiro start do Postgres)
│   └── migrations/       # migrações manuais (ex.: ids varchar → uuid)
├── docs/
│   ├── DEPLOY-UBUNTU.md      # passo a passo do servidor
│   └── REVISAO-TECNICA.md    # diagnóstico e correções aplicadas
├── docker-compose.yml
└── docker-compose.dev.yml
```

---

## Testes

```bash
cd backend
./mvnw test          # 19 testes: criptografia, JWT, paginação, regras de usuário
```

> Os testes não precisam de banco: são unitários (JUnit 5 + Mockito + AssertJ).
> Em containers que bloqueiam `attach` da JVM, o `pom.xml` já passa
> `-Djdk.attach.allowAttachSelf=true` para o Mockito.

Frontend (verificação de tipos e templates):

```bash
cd frontend
npx ngc -p tsconfig.app.json --noEmit   # strict + strictTemplates
npm run build                           # bundle de produção
```

---

## Decisões de arquitetura

- **Um WebDriver por execução.** O driver é criado no início e encerrado no
  `finally`. Antes o bean era `prototype` mas injetado em singletons: na prática
  havia um único Chrome compartilhado, nunca fechado.
- **Chrome fora da imagem da API.** Em Docker o navegador roda no container
  `selenium/standalone-chromium` com `/dev/shm` de 2 GB. A imagem da API fica
  pequena e o Chrome não morre por falta de memória compartilhada.
- **Concorrência com `compareAndSet`.** O `RobotService` é o único ponto que
  inicia execuções; não existe mais a janela entre "checar se está rodando" e
  "iniciar".
- **Idempotência no banco.** A constraint `(user_id, url)` é a garantia final;
  a checagem antes da candidatura evita candidatura duplicada no site.
- **Confirmação de candidatura.** O robô só marca `CANDIDATADA` quando o site
  exibe a confirmação; caso contrário, `PENDENTE`.
- **Credenciais reversíveis em GCM.** A senha do InfoJobs precisa ser
  descriptografada para o login; GCM dá confidencialidade **e** integridade.
  Valores antigos em ECB continuam legíveis e são regravados automaticamente.
- **Configuração tipada.** `@ConfigurationProperties` no lugar de `@Value`
  espalhado; validação no boot em vez de segredo padrão silencioso.

---

## Troubleshooting

| Sintoma | Causa provável | Ação |
|---|---|---|
| App não sobe: `JWT_SECRET não configurado` | falta variável | gere e preencha o `.env` |
| `Falha no login do InfoJobs` | credencial errada ou conta bloqueada | redefina com `PasswordResetTool` ou pelo painel admin |
| `session deleted because of page crash` | `/dev/shm` pequeno | mantenha `shm_size: 2gb` no serviço selenium |
| Robô "rodando" para sempre | processo travado em um `wait` | veja `docker compose logs app`, há timeout de 45 s por página |
| 401 em todas as chamadas | token expirado | o frontend redireciona para o login automaticamente |
| Frontend 404 em rotas internas | SPA fallback | confira `try_files ... /index.html` no `nginx.conf` |

Logs:

```bash
docker compose logs -f app
docker compose logs -f selenium
ls screenshots/     # prints das falhas (volume Docker)
```

---

## Licença

MIT — veja `LICENSE`.
