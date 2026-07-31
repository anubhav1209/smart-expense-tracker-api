# ---------- build ----------
# The jar is built inside the image, so the host needs only Docker.
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build

# pom first: this layer is cached, so editing code does not re-download dependencies
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
COPY tests ./tests

# Tests run via `./mvnw test`; skipping them here keeps image builds fast
RUN mvn -B -q clean package -DskipTests

# ---------- runtime ----------
FROM eclipse-temurin:17-jre-jammy AS runtime

# curl is only needed by the HEALTHCHECK below
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

RUN groupadd --system --gid 1001 appgroup \
    && useradd --system --uid 1001 --gid appgroup --create-home appuser

WORKDIR /app
COPY --from=build /build/target/expense-tracker-api.jar /app/app.jar
RUN chown -R appuser:appgroup /app
USER appuser

ENV PORT=8080 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75.0"
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
    CMD curl -fsS "http://localhost:${PORT}/actuator/health" || exit 1

# exec so the JVM is PID 1 and gets SIGTERM directly for a graceful shutdown
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
