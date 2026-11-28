# Stage 1: Build with Maven and JDK 21
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /build

# Copy pom.xml first to leverage Docker layer caching for dependencies
COPY pom.xml .
RUN mvn dependency:go-offline -B || true

# Copy application source and build the executable Spring Boot JAR
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Minimal Java 21 runtime image
FROM eclipse-temurin:21-jre-jammy AS runtime

WORKDIR /app

# Install curl for container health checks and clean apt cache
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Create non-root user and group, and prepare persistent uploads directory
RUN groupadd --system appgroup \
    && useradd --system --gid appgroup --create-home appuser \
    && mkdir -p /app/uploads \
    && chown -R appuser:appgroup /app

# Copy executable JAR from builder stage
COPY --from=builder --chown=appuser:appgroup /build/target/contentService-0.0.1-SNAPSHOT.jar /app/app.jar

USER appuser

# Content Service default port
EXPOSE 8082

# Container-aware JVM memory and startup settings
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:InitialRAMPercentage=50.0 -XX:+UseG1GC -Djava.security.egd=file:/dev/./urandom"

HEALTHCHECK --interval=15s --timeout=5s --start-period=45s --retries=5 \
    CMD curl -fsS http://localhost:${SERVER_PORT:-8082}/v3/api-docs >/dev/null || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
