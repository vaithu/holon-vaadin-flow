# Runs the pre-built sample CRM jar (build it first: mvn -pl samples/crm-app -am package -DskipTests).
# Build context: loadtest-platform/
FROM eclipse-temurin:25-jre-noble
# curl is used by the container health check.
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 10001 crm
WORKDIR /app
COPY samples/crm-app/target/sample-crm-app-0.1.0-SNAPSHOT.jar app.jar
USER crm
EXPOSE 8080 8082
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
