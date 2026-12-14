# k6 worker agent (Phase 4): registers with the control plane, runs its execution segment of each assigned run with
# k6 and reports results. Build the jar first: mvn -pl k6-worker -am package -DskipTests. Build context: loadtest-platform/
FROM grafana/k6:2.4.0 AS k6

FROM eclipse-temurin:25-jre-noble
COPY --from=k6 /usr/bin/k6 /usr/local/bin/k6
RUN useradd --system --uid 10003 --create-home k6worker \
 && mkdir -p /work \
 && chown k6worker /work
WORKDIR /app
COPY k6-worker/target/k6-worker-0.1.0-SNAPSHOT.jar app.jar
USER k6worker
ENV WORKER_K6_BINARY=/usr/local/bin/k6 \
    WORKER_WORK_DIR=/work
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=25", "-jar", "/app/app.jar"]
