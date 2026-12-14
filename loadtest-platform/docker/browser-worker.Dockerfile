# Browser worker agent (Phase 5): registers with the control plane as a playwright worker and runs real browsers
# (one Chromium per browser user) executing uploaded BrowserScenario jars. Build the jar first:
# mvn -pl browser-worker -am package -DskipTests. Build context: loadtest-platform/
# The Playwright image ships the browsers matching the worker's Playwright version (1.63.0) but only Java 21, so
# the Java 25 runtime (the platform minimum) is copied in from the Temurin image.
FROM eclipse-temurin:25-jre-noble AS jre
FROM mcr.microsoft.com/playwright/java:v1.63.0-noble
COPY --from=jre /opt/java/openjdk /opt/java/openjdk-25
ENV JAVA_HOME=/opt/java/openjdk-25 \
    PATH=/opt/java/openjdk-25/bin:$PATH
RUN mkdir -p /work \
 && chown pwuser /work
WORKDIR /app
COPY browser-worker/target/browser-worker-0.1.0-SNAPSHOT.jar app.jar
USER pwuser
ENV WORKER_WORK_DIR=/work \
    PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1
ENTRYPOINT ["/opt/java/openjdk-25/bin/java", "-XX:MaxRAMPercentage=25", "-jar", "/app/app.jar"]
