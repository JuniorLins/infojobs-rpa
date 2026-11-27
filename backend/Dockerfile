# syntax=docker/dockerfile:1.7
# =============================================================================
# Backend (Spring Boot) — build multi-stage
#
# O Chrome NÃO fica nesta imagem: em produção o navegador roda no container
# do Selenium Grid (serviço "selenium" do docker-compose) e a aplicação só
# conversa com ele via RemoteWebDriver. Isso deixa a imagem ~300 MB menor e
# evita o clássico problema de /dev/shm pequeno derrubando o Chrome.
# =============================================================================

# ---------- Estágio 1: dependências + build ----------
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build

# Camada de dependências (só é refeita quando o pom muda)
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -DskipTests package

# Extrai as camadas do jar (dependencies, loader, snapshot, application)
FROM build AS layers
WORKDIR /layers
RUN java -Djarmode=layertools -jar /build/target/infojobs-*.jar extract

# ---------- Estágio 2: runtime ----------
FROM eclipse-temurin:17-jre-jammy AS runtime

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 1001 app \
    && useradd --system --uid 1001 --gid app --home /app --shell /usr/sbin/nologin app

WORKDIR /app

# Camadas na ordem que menos muda para a que mais muda
COPY --from=layers --chown=app:app /layers/dependencies/ ./
COPY --from=layers --chown=app:app /layers/spring-boot-loader/ ./
COPY --from=layers --chown=app:app /layers/snapshot-dependencies/ ./
COPY --from=layers --chown=app:app /layers/application/ ./

RUN mkdir -p /app/screenshots && chown -R app:app /app/screenshots

ENV TZ=America/Sao_Paulo \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Duser.timezone=UTC -Dfile.encoding=UTF-8"

USER app

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8080/actuator/health/liveness || exit 1

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
