# Build the jar first:  mvn -Pproduction -DskipTests package   (repository root)
# Build from demo/:      docker build -f docker/Dockerfile -t crm-demo .
FROM eclipse-temurin:25-jre AS extract
WORKDIR /build
COPY target/holon-vaadin-flow-demo-*.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination layers

FROM eclipse-temurin:25-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
 && groupadd --system --gid 10001 app && useradd --system --uid 10001 --gid app --no-create-home app
WORKDIR /app
COPY --from=extract /build/layers/dependencies/ ./
COPY --from=extract /build/layers/spring-boot-loader/ ./
COPY --from=extract /build/layers/snapshot-dependencies/ ./
COPY --from=extract /build/layers/application/ ./
USER app:app

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC -XX:+UseCompactObjectHeaders -XX:+UseStringDeduplication -XX:MaxGCPauseMillis=200 -XX:+ExitOnOutOfMemoryError" \
    SERVER_PORT=8080 \
    SERVER_SHUTDOWN=graceful \
    SPRING_H2_CONSOLE_ENABLED=false \
    LOGGING_LEVEL_ROOT=WARN

EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=4 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java -Dvaadin.productionMode=true $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
