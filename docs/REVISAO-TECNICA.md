# Revisão técnica — InfoJobs RPA

**Escopo:** leitura completa do backend (Spring Boot), do frontend (Angular 22)
e da infraestrutura (Docker/Compose/Nginx), com correções aplicadas.
**Base analisada:** o `Rpa-Infojobs.zip` enviado (backend `3.3.5`, Angular `22.2.3`).

---

## 1. Resumo executivo

O projeto tem uma **boa base estrutural** — camadas separadas
(controller/service/repository/dto), DTOs como `record`, JWT stateless,
BCrypt, tratamento global de exceções e um frontend com Material e rotas
lazy. Isso não é pouco: muita gente não chega nesse nível.

O problema é que a base **não estava ligada corretamente**: a configuração
nunca era carregada, os segredos eram fixos no código, o agendador não
funcionava e o controle de concorrência do robô tinha uma corrida que
permitiria duas execuções simultâneas. Ou seja: o desenho estava certo, a
fiação estava errada.

| Área | Nota | Comentário curto |
|---|---|---|
| Estrutura de pacotes | 8/10 | Bem organizada, só misturava `exception` dentro de `robot` |
| Configuração | 2/10 | `application.properties` fora do classpath; tudo hardcoded |
| Segurança | 4/10 | BCrypt/JWT ok, mas chaves fixas, ECB, credenciais pessoais versionadas |
| Persistência | 5/10 | Modelo simples e funcional, sem FK, `@Data` em entidade, sem migration |
| Concorrência do robô | 3/10 | Estado mutável em singleton + TOCTOU no controller |
| Robustez do RPA | 4/10 | Sem confirmação de candidatura, `Thread.sleep`, seletores frágeis |
| Frontend | 5/10 | Funcional, mas com bug de endpoint, token sem expiração e `any` |
| Docker/infra | 4/10 | Build funcional, mas Chrome no mesmo container, sem healthcheck, segredos |
| Testes | 1/10 | Nenhum teste real; os existentes quebrados |

**Veredito:** dava para colocar em produção com risco alto de (a) vazar
credenciais, (b) candidatura duplicada/incorreta e (c) robô travado até
restart. Depois das correções abaixo, a base está sólida para um servidor
único no Ubuntu, com os próximos passos bem definidos na seção 7.

---

## 2. Achados priorizados

Legenda: 🔴 crítico · 🟠 alto · 🟡 médio · 🔵 baixo

### 🔴 Críticos

| # | Achado | Evidência | Correção aplicada |
|---|---|---|---|
| 1 | **A configuração da aplicação nunca era carregada.** Não existe `src/main/resources` no projeto: `application.properties` estava na raiz do módulo, fora do classpath do jar. Consequência: os `@Value` foram comentados um a um e os valores foram fixados no código (JWT, AES, admin). | `backend/application.properties` (raiz do módulo); `JwtService.java:19-23`, `AesEncryptionService.java:16-17`, `DataInitializer.java:27-37` | `src/main/resources/application.yml` + perfis `dev`/`prod` + `@ConfigurationProperties` tipados |
| 2 | **Credenciais reais no repositório.** `.env` com e-mail e senha pessoal do InfoJobs, senha `admin123`, chave AES de exemplo; as mesmas chaves repetidas em dois `docker-compose.yml` e no README. | `.env:28-31`; `docker-compose.yml:10,33,34`; `backend/docker-compose.yml:6-8,27-36` | `.env` removido do pacote; `.env.example` só com placeholders; `docker-compose.yml` usa `${...}` |
| 3 | **AES/ECB sem IV e com chave fixa.** ECB é determinístico (mesma senha → mesmo texto cifrado) e não é autenticado: dá para manipular o ciphertext sem detectar. | `AesEncryptionService.java:14` | `AES/GCM/NoPadding`, IV aleatório de 12 bytes, tag de 128 bits, formato `v1:`. Valores antigos em ECB continuam legíveis e são regravados |
| 4 | **Race condition nas credenciais do robô.** `InfojobsRobot` é singleton com campos mutáveis; `executarParaUsuario()` chama `carregarCredenciais()` **antes** de adquirir o semáforo. Duas chamadas simultâneas podem fazer a execução A usar a conta de B. | `InfojobsRobot.java:23-30,50-66,73-76` | Estado por execução (`RobotExecution`); credenciais em variável local; lock atômico no `RobotService` |
| 5 | **TOCTOU ao iniciar o robô.** O controller verifica `isRunning()` e só depois enfileira a tarefa; e `executar()` retorna em silêncio quando ocupado — mas o controller responde **202 "Robô iniciado"**. | `RobotController.java:28-46`, `InfojobsRobot.java:73-76` | `AtomicBoolean.compareAndSet` no `RobotService`; 409 `ROBOT_BUSY` quando ocupado |
| 6 | **O agendador nunca funcionou.** `RobotScheduler` chama `executar()` sem carregar credenciais → `RuntimeException("Credenciais não carregadas")` em toda execução de 08h/12h/18h. O README anunciava o recurso. | `RobotScheduler.java:33` | Scheduler itera usuários ativos e roda via `RobotService.executarBloqueante` |
| 7 | **WebDriver único, nunca encerrado.** O bean é `prototype`, mas é injetado em pages que são singletons — o Spring resolve **uma vez**, no boot. O `destroyMethod="quit"` não se aplica a prototype criado fora do container. Se a sessão do Chrome cai, o robô quebra até reiniciar a aplicação. | `WebDriverConfig.java:21-23`; `BasePage.java:17-18` | `SeleniumDriverFactory` cria um driver **por execução**, com `quit()` no `finally` |
| 8 | **Candidatura marcada como feita sem confirmação.** `candidatar()` retorna `true` logo após o clique. O banco registra `CANDIDATADA` mesmo se o site rejeitou/não abriu o formulário. | `JobDetailsPage.java:178-211` | `CandidaturaResultado` com `ENVIADA`, `JA_CANDIDATADA`, `NAO_CONFIRMADA`, `BOTAO_NAO_ENCONTRADO`, `ERRO`; só `ENVIADA`/`JA_CANDIDATADA` viram `CANDIDATADA` |
| 9 | **Candidatura duplicada.** A checagem de duplicidade acontece **depois** de já ter clicado em candidatar. Rodar o robô duas vezes reenvia a candidatura. | `InfojobsRobot.java:164-204` | Idempotência: checagem por URL **antes** de candidatar + constraint única `(user_id, url)` |
| 10 | **Frontend chamando endpoint errado.** `getVagas()` monta `GET /api` (sem `/vagas`) porque usa `apiUrl` direto na URL. | `frontend/.../core/services/vaga.ts:31` | Endpoint explícito `/api/vagas` |
| 11 | **Banco exposto e senha fraca.** `ports: 5432:5432` publica o Postgres em todas as interfaces com senha `infojobs_pass123`. | `docker-compose.yml:11-12` | Porta não publicada; credenciais via `.env` com `:?` (falha se ausente) |
| 12 | **`@Data` em entidade JPA.** `toString()` gerado inclui `password` e `infojobsPassword` → senha em log/exceção. `equals/hashCode` com todos os campos quebra `Set`/cache de 1º nível. | `User.java:18`, `Vaga.java:14` | `@Getter/@Setter`, `@ToString(onlyExplicitlyIncluded)`, `equals/hashCode` por `id`, `@JsonIgnore` nos segredos |

### 🟠 Altos

| # | Achado | Evidência | Correção |
|---|---|---|---|
| 13 | Sem FK entre `vagas.user_id` (String) e `users.id`; sem índice. Vagas órfãs e `count` lento. | `Vaga.java:25-26` | `@ManyToOne` + FK + índices `(user_id, data_captura)` e `(user_id, status)` |
| 14 | `GenerationType.UUID` em campo `String`: mapeamento inconsistente (coluna `varchar` em vez de `uuid`). | `User.java:24-26` | `UUID id` tipado + script `db/migrations/01-uuid-ids.sql` |
| 15 | `UserService.createUser` captura `Exception` genérica e devolve `e.getMessage()` ao cliente — vaza detalhe interno e transforma erro de banco em 400 "erro de criptografia". | `UserService.java:33-51` | Exceções específicas (`UserAlreadyExistsException` → 409) e mensagens de domínio |
| 16 | `SecurityConfig` sem `authenticationEntryPoint`: token ausente/expirado devolve **403** (ou HTML), não 401 JSON. | `SecurityConfig.java:33-48` | `RestAuthenticationEntryPoint` + `RestAccessDeniedHandler` em JSON |
| 17 | `GlobalExceptionHandler` não cobre JSON malformado, tipo inválido, violação de integridade nem erros do filter chain. | `robot/exception/GlobalExceptionHandler.java` | 12 handlers + `ApiError` com `code` e `traceId` |
| 18 | JWT: segredo fixo, sem `issuer`, sem validação de tamanho; `isTokenValid` usa `equals` case-sensitive e o filtro engole qualquer `Exception`. | `JwtService.java:20,46-53`; `JwtAuthenticationFilter.java:57-60` | Validação no boot, `issuer` + clock skew, `JwtException` separada, comparação normalizada |
| 19 | `sortBy` vindo do usuário vai direto ao `Sort.by` → 500 com campo inválido. | `VagaService.java:35-39` | Lista branca de campos + clamp de `size` (1..100) e `page >= 0` |
| 20 | Token no `localStorage` sem checagem de expiração; `isLoggedIn()` só vê se a string existe; sem logout em 401. | `auth.ts:56-58`; `auth-interceptor.ts:9` | Expiração persistida, `signal` de sessão, `errorInterceptor` desloga em 401 |
| 21 | Painel "atualiza" com `setTimeout(3000)` e `ChangeDetectorRef.detectChanges()` manual. | `dashboard.ts:22,39,53-56` | Polling com `timer` + signals; `detectChanges` removido |
| 22 | `InfojobsRobot` reindexa a lista a cada iteração (`getNumeroVagasPagina()` relê o DOM) e navega por índice → pula vagas quando o DOM muda. | `InfojobsRobot.java:106-111,130-146`; `SearchPage.java:264-309` | Coleta de URLs uma vez; abre cada URL diretamente |
| 23 | Esperas fixas (`Thread.sleep` 1500/500/1000) e XPath absoluto `/html/body/form/div[3]/div/div/span`. | `SearchPage.java:274,292,316`; `LoginPage.java:168` | `WebDriverWait` + `ExpectedConditions` com fallback por seletor; XPath absoluto removido |
| 24 | Sem screenshot em falha: diagnosticar erro de RPA sem imagem é quase impossível. | — | `ScreenshotService` grava PNG em volume Docker |
| 25 | `docker-compose` sem healthcheck do app, `depends_on` sem condição e Postgres sem `restart`. | `docker-compose.yml:37-39,51-52` | Healthchecks + `condition: service_healthy` + `restart: unless-stopped` |
| 26 | Backend com Chrome+chromedriver na mesma imagem, como root, sem `shm_size`, baixando driver em runtime. | `backend/Dockerfile:10-29` | API enxuta (JRE + non-root) e Chrome no container `selenium` com `shm_size: 2gb` |
| 27 | Frontend com `npm install --legacy-peer-deps` (não reprodutível). | `frontend/Dockerfile:7` | `npm ci` com `package-lock.json` |
| 28 | Nginx sem gzip, sem cache de assets, sem headers de segurança, sem timeouts. | `frontend/nginx.conf` | gzip, `immutable` para assets, CSP/X-Frame-Options/Referrer-Policy, timeouts de proxy |
| 29 | `README.md` diz Spring Boot **4.0.3** (o `pom` tem 3.3.5) e anuncia Adminer que não existe. | `README.md:49,124` | README reescrito a partir do código |
| 30 | `RobotMain` é um segundo `@SpringBootApplication` com `Thread.join()` — dead code que confunde. | `RobotMain.java` | Removido |
| 31 | `ResetarSenhas` imprime senhas em texto claro e tem credenciais hardcoded. | `ResetarSenhas.java:39-41,79-80` | `PasswordResetTool` via argumentos, sem eco de senha |
| 32 | `tsconfig.json` sem `strict`; `form.value as any`. | `tsconfig.json`; `login.ts:50` | `strict`, `strictTemplates`, `noUnusedLocals`; formulário tipado |

### 🟡 Médios / 🔵 Baixos

| # | Achado | Correção |
|---|---|---|
| 33 | `DataInitializer` roda sempre e cria admin com credenciais pessoais. | `AdminSeeder` opt-in (`SEED_ENABLED`), lê do ambiente, avisa para trocar a senha |
| 34 | `@EnableScheduling` duplicado (app + scheduler) | Apenas na classe principal |
| 35 | `Vaga` tinha `dataCaptura` **e** `createdAt` como `@CreationTimestamp` | Coluna única + `updated_at` |
| 36 | `UserRepository.findByInfojobsEmail` existia, mas nada impedia duas contas usarem o mesmo InfoJobs | Validação no `UserService` (evita candidatura duplicada no site) |
| 37 | `PageResponse` ok, mas sem proteção de `size` | Limitado a 100 no service |
| 38 | `application.properties` em CP1252 (acentos quebram editores UTF-8) | `application.yml` em UTF-8 |
| 39 | Sem `traceId` nos logs/erros | `RequestIdFilter` (MDC + header `X-Request-Id`) + campo no `ApiError` |
| 40 | Sem logs estruturados de início/fim de execução | `RobotExecution` com etapa atual, contadores e duração |
| 41 | Testes inexistentes (`contextLoads` exigia banco) e specs Angular importando classes que não existem (`Auth` vs `AuthService`) | 19 testes unitários no backend; specs obsoletos removidos |

---

## 3. Crédito onde é devido

- **Separação em camadas** correta e consistente — fácil de navegar.
- **DTOs como `record`** (`PageResponse`, `VagaResponse`, `ProfileResponse`).
- **`CustomUserDetailsService`** + `DaoAuthenticationProvider`: caminho certo.
- **`GlobalExceptionHandler`** já existia (faltava cobertura, não a ideia).
- **`VagaSpecification`**: Specifications em vez de `@Query` gigante.
- **Deduplicação por URL** já estava pensada (só estava na ordem errada).
- **Frontend com rotas lazy + guard + interceptor funcional** — padrão moderno.
- **Comentários no código** explicando o "porquê" de várias correções anteriores.

---

## 4. O que mudou na prática (mapa de arquivos)

```
backend/src/main/resources/     ← NOVO  application.yml, dev, prod
backend/.../config/             ← properties tipadas, seed, CORS, executor, requestId
backend/.../robot/              ← driver por execução, RobotExecution, RobotService,
                                  ScreenshotService, page objects sem estado
backend/.../web/                ← ApiError, handler global, 401/403 JSON
backend/.../exception/          ← exceções de domínio (fora do pacote robot)
backend/.../model/              ← UUID, FK, sem @Data, builder defaults
backend/.../tools/              ← PasswordResetTool (substitui ResetarSenhas)
backend/src/test/               ← 19 testes
frontend/src/app/core/          ← models, storage, services com signals, interceptors
frontend/src/app/features/      ← templates com @if/@for, acessibilidade, SCSS
docker-compose.yml              ← env, healthchecks, selenium, sem porta do banco
docker-compose.dev.yml          ← NOVO  postgres + adminer só em 127.0.0.1
db/init, db/migrations          ← NOVO  schema inicial e migração varchar→uuid
docs/                           ← NOVO  deploy e esta revisão
```

Contagem: **41 arquivos** do projeto original alterados ou substituídos,
**18 novos**, **9 removidos** (dead code / duplicados / specs quebrados).

---

## 5. O que eu **não** fiz (e por quê)

Transparência importa mais que "parecer completo":

| Item | Por que não | Como fazer |
|---|---|---|
| **Flyway** | O toolchain offline do ambiente não tinha as versões compatíveis; e uma migração mal configurada **impede o boot** em produção. Preferi entregar `db/init` + `db/migrations` versionados e deixar a decisão consciente. | `flyway-core` + `flyway-database-postgresql` 10.x, `ddl-auto=validate`, `V1__baseline.sql` = `db/init/01-schema.sql` |
| **Rate limit no login** | Precisa de dependência nova (Bucket4j) ou de um filtro próprio; requer teste de carga para calibrar. | Bucket4j + `CaffeineCache`, 5 tentativas/15 min por IP+e-mail |
| **Refresh token** | Muda o contrato da API e o fluxo do frontend; hoje 8h de validade cobre o uso. | access 15 min + refresh 7 dias em cookie `HttpOnly` |
| **Zoneless** | Funciona (Angular 22 + signals), mas sem rodar o app não daria para garantir que nenhuma tela "congela". Deixei zona ligada e documentei. | remover `zone.js` do `polyfills`, `provideZonelessChangeDetection()` |
| **Testes E2E do robô** | Exigiria conta real do InfoJobs + browser; melhor em pipeline dedicado. | Playwright/Selenium com página HTML de fixture |
| **OpenAPI (springdoc)** | Dependência indisponível offline. | `springdoc-openapi-starter-webmvc-ui` 2.6.0 |
| **Métricas Prometheus** | Não validadas no ambiente. | `micrometer-registry-prometheus` + scrape do `/actuator/prometheus` |

---

## 6. Como validar o que foi entregue

```bash
# Backend
cd backend
./mvnw -q -DskipTests compile
./mvnw test                    # 19 testes
./mvnw -DskipTests package

# Frontend
cd frontend
npm ci
npx ngc -p tsconfig.app.json --noEmit   # strict + strictTemplates (0 erros)
npm run build

# Infra
docker compose config --quiet
docker compose up -d --build
curl -s http://localhost/actuator/health
```

Resultado obtido nesta revisão:

- `mvn compile` → **BUILD SUCCESS**
- `mvn test` → **19 testes, 0 falhas**
- `ngc --noEmit` → **0 erros, 0 warnings** (com `strict` e `strictTemplates`)
- Compilação de todos os SCSS → **ok**
- `docker compose config` → **válido**

> O `ng build` completo não pôde ser executado neste ambiente (o sandbox
> bloqueia o spawn do esbuild), por isso validei em três frentes: TypeScript,
> templates Angular e Sass — que são justamente onde um build quebraria.

---

## 7. Roadmap sugerido

**Agora (segurança, antes de qualquer deploy)**

1. Considerar **vazados** o e-mail/senha do InfoJobs e as chaves que estavam no
   `.env`/compose: trocar a senha do InfoJobs, gerar novo `JWT_SECRET`, nova
   `INFOJOBS_AES_KEY` (regravando as credenciais com `PasswordResetTool`),
   nova senha de banco.
2. `chmod 600 .env`, `.env` no `.gitignore` (já está) e **remover do histórico
   do Git** (`git filter-repo`) se o repositório já foi para algum lugar.

**30 dias**

3. Flyway + `ddl-auto=validate`.
4. Rate limit no login e bloqueio progressivo.
5. Pin do Selenium Grid por digest (`latest` pode quebrar seletores a cada
   atualização do Chrome) e teste de fumaça do robô em horário controlado.
6. Backup automatizado testado (restaurar em banco temporário).

**60 dias**

7. OpenAPI + coleção Postman gerada.
8. Métricas Prometheus/Grafana (execuções, candidaturas, duração, falhas).
9. Testes de integração com Testcontainers (Postgres real).
10. CI: `./mvnw verify` + `ng build` + `docker build` em PR.

**90 dias**

11. Fila de execução persistida (tabela `robot_jobs` + `SKIP LOCKED`) para
    sobreviver a restart e permitir mais de um worker.
12. Refresh token em cookie `HttpOnly` (hoje o token fica no `localStorage`).
13. Migrar timestamps para `Instant`/`timestamptz`.

---

## 8. Observações finais (o "parecer")

O projeto **não é amador** — é um projeto pessoal bem intencionado que cresceu
por tentativa e erro, e isso aparece nos comentários ("O erro era aqui porque
o método tinha sumido", "Correção: BusinessException recebe apenas a
mensagem"). O padrão que se repetia era sempre o mesmo: **quando a configuração
externa não funcionava, o valor ia para o código**. Isso é compreensível e é
exatamente o tipo de dívida que custa caro depois — porque a aplicação passa a
"funcionar por acidente" (só funciona porque o `docker-compose` injeta as
variáveis de ambiente) e ninguém consegue rodar local sem o container.

A correção estrutural mais importante não foi trocar biblioteca nem adicionar
recurso: foi **devolver o controle para a configuração** e **tirar o estado
global do robô**. Com isso, o resto (GCM, confirmação de candidatura,
idempotência, driver por execução) encaixou naturalmente.

Para o cenário que você descreveu — um servidor Ubuntu rodando banco, API e RPA
em Docker — a stack agora está coerente: API pequena, navegador isolado com
memória compartilhada adequada, healthchecks reais e segredos fora da imagem.
