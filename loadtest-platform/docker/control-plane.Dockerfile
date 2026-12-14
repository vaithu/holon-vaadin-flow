# Runs the pre-built control plane jar (build it first: mvn -pl control-plane -am package -DskipTests).
# Build context: loadtest-platform/
FROM eclipse-temurin:25-jre-noble
# curl is used by the container health check.
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 10002 controlplane
WORKDIR /app
COPY control-plane/target/control-plane-0.1.0-SNAPSHOT.jar app.jar
USER controlplane
EXPOSE 8090 8091
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
