# syntax=docker/dockerfile:1

# ---------- Build ----------
FROM maven:3.10.0-eclipse-temurin-27 AS build

WORKDIR /workspace

# Compila a aplicação reaproveitando o cache local do Maven entre builds.
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests package

# Extrai o jar em camadas para imagens menores e cacheáveis.
RUN java -Djarmode=tools -jar target/*.jar extract --layers --destination extracted

# ---------- Runtime ----------
FROM eclipse-temurin:21-jre-alpine

# Usuário sem privilégios.
RUN addgroup -S app && adduser -S app -G app

WORKDIR /app

COPY --from=build --chown=app:app /workspace/extracted/dependencies/ ./
COPY --from=build --chown=app:app /workspace/extracted/snapshot-dependencies/ ./
# O formato tools do Boot 4 gera um jar de aplicação com Main-Class direto e
# Class-Path apontando para lib/ (camada dependencies), sem JarLauncher.
COPY --from=build --chown=app:app /workspace/extracted/application/*.jar ./app.jar

USER app

ENV TZ=UTC
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
    CMD wget -q --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
