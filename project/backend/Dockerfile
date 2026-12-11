# syntax=docker/dockerfile:1
# Multi-stage build for the LifeLink Spring Boot backend.
# The host JDK (e.g. Java 25) is irrelevant: we always compile and run on Java 21.

FROM maven:3.10.2-eclipse-temurin-21-noble AS build
WORKDIR /workspace

COPY pom.xml ./

COPY src ./src
RUN mvn -B -ntp -DskipTests -DskipITs package \
 && cp "$(find target -maxdepth 1 -type f -name '*.jar' \
        ! -name '*sources*' ! -name '*javadoc*' | head -n 1)" /workspace/app.jar

FROM eclipse-temurin:21.0.13.1_2-jre-alpine-3.24 AS runtime-base
LABEL org.opencontainers.image.title="LifeLink backend" \
      org.opencontainers.image.description="Spring Boot API (Java 21 runtime)"

# Keep the pinned Java runtime but apply currently available Alpine security fixes.
RUN apk upgrade --no-cache

# Unprivileged, fixed UID/GID. No shell-based root processes at runtime.
RUN addgroup -S -g 10001 app \
 && adduser -S -u 10001 -G app app

WORKDIR /app
ENV JAVA_OPTS="-Xms128m -Xmx512m" \
    SPRING_PROFILES_ACTIVE=mongodb
USER app
EXPOSE 8080

# Alpine ships busybox nc, so this works without adding curl to the runtime image.
HEALTHCHECK --interval=10s --timeout=5s --start-period=40s --retries=10 \
  CMD nc -z 127.0.0.1 8080 || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

# CI reuses the exact JAR already tested by Maven verify, avoiding a second
# remote dependency resolution while keeping the local Compose build standalone.
FROM runtime-base AS runtime-prebuilt
ARG APP_JAR=ci-artifact/lifelink-backend-1.0.0.jar
COPY --chown=app:app ${APP_JAR} /app/app.jar

# Default target remains the self-contained developer build.
FROM runtime-base AS runtime-local
COPY --from=build --chown=app:app /workspace/app.jar /app/app.jar
