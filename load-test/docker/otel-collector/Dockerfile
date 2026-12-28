# OpenTelemetry Collector (contrib) with a shell, so Docker can health-check it.
# The upstream image is distroless; the statically linked binary is copied unchanged.
ARG OTELCOL_VERSION=0.166.0
FROM otel/opentelemetry-collector-contrib:${OTELCOL_VERSION} AS otelcol

FROM alpine:3.24.4
RUN adduser -D -H -u 10001 otel
COPY --from=otelcol /otelcol-contrib /otelcol-contrib
USER 10001
EXPOSE 4317 4318 8889 13133
ENTRYPOINT ["/otelcol-contrib"]
CMD ["--config=/etc/otelcol-contrib/config.yaml"]
