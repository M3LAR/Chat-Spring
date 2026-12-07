# syntax=docker/dockerfile:1.7

# ---------------------------------------------------------------------------
# Etapa 1: compilación. Descarga dependencias Maven y genera el fat jar.
# El resultado NO contiene Maven, JDK ni el repositorio local ~/.m2.
# ---------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21-alpine AS build

WORKDIR /build

COPY pom.xml ./
RUN mvn -B -ntp -DskipTests dependency:go-offline

COPY src ./src

RUN mvn -B -ntp -DskipTests package

# ---------------------------------------------------------------------------
# Etapa 2: runtime mínimo. Solo JRE + el jar + carpetas de datos.
# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine AS runtime

ARG VERSION=dev
ARG REVISION=unknown

LABEL org.opencontainers.image.title="Chat-Spring API" \
      org.opencontainers.image.description="API y WebSocket de Chat-Spring" \
      org.opencontainers.image.source="https://github.com/M3LAR/Chat-Spring" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.revision="${REVISION}"

RUN addgroup -g 10001 -S app \
    && adduser -S -D -H -u 10001 -G app -h /app app

WORKDIR /app

COPY --from=build --chown=app:app /build/target/*.jar /app/app.jar

RUN mkdir -p /app/uploads /app/logs \
    && chown -R app:app /app

USER 10001:10001

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD ["nc", "-z", "127.0.0.1", "8080"]

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
