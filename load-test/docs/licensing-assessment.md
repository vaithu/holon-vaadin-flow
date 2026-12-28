# Licensing Assessment

Requirement (spec §2, §4): open-source, self-hosted, no mandatory commercial dependency; verify licensing before
selecting dependencies.

## Vaadin official load-testing toolchain

| Artifact | Purpose | Licence finding |
|---|---|---|
| `com.vaadin:testbench-converter-plugin` | Maven plugin converting Playwright HAR recordings to k6 scripts | Vaadin Commercial License (part of TestBench). Its k6 mojo base class runs Vaadin's `LicenseChecker` for product `vaadin-testbench`, so a TestBench subscription or trial key is required at build time. |
| `com.vaadin:testbench-loadtest-support` | Server-side helpers for load tests | Vaadin Commercial License. |

**Decision.** The official converter is not a mandatory dependency. The platform ships its own converter
(`open-vaadin`) behind the `HarToK6Converter` SPI. Teams that own a TestBench licence can choose the
`vaadin-official` adapter (`--converter vaadin-official`), which invokes the plugin through Maven. That adapter
was **not executed** in Phase 1 because no licence key is available on the build machine.

The `open-vaadin` converter was written from observation of the wire protocol (see protocol-investigation.md).
No Vaadin TestBench code was copied or decompiled.

Vaadin Observability Kit 5 was also reviewed and excluded: it is commercially licensed and its current
requirements are Vaadin 25.4+, while this project remains on the Vaadin 25.3 baseline. The platform keeps its
existing Micrometer/OpenTelemetry instrumentation and adds its own optional sampled UI component counts instead.

## Components used

| Component | Use | Licence | Notes |
|---|---|---|---|
| Vaadin Flow 25.3 + core components (Grid, Dialog, Select, …) | Sample app | Apache 2.0 | No commercial components used. |
| Spring Boot 4.1 / Spring Security | Sample app | Apache 2.0 | |
| Micrometer, Prometheus registry | Metrics | Apache 2.0 | |
| PostgreSQL 18 | App database | PostgreSQL License | |
| zonky `embedded-postgres` | Local DB without Docker | Apache 2.0 | Dev/PoC only. |
| Playwright for Java | Recording | Apache 2.0 | Uses the locally installed Edge channel. |
| Jackson 3 | Converter | Apache 2.0 | |
| JUnit 6 | Tests | EPL 2.0 | Test scope only. |
| **Grafana k6** | Load generator | **AGPL-3.0** | Run as an unmodified, separate executable. AGPL obligations apply if k6 itself is modified and offered over a network; generated scripts and our runtime library are our own work. |
| **Grafana OSS** | Dashboards | **AGPL-3.0** | Unmodified container image; same reasoning. |
| Prometheus | Metrics store | Apache 2.0 | |
| OpenTelemetry Collector (contrib) | Telemetry pipeline | Apache 2.0 | |
| postgres-exporter | DB metrics | Apache 2.0 | |

## Telemetry / data sharing

- k6 sends anonymous usage reports by default; all scripts and the compose file pass `--no-usage-report`.
- Grafana analytics and update checks are disabled in the compose file.
- Nothing is sent to Grafana Cloud or any SaaS.

## Recommendation

Phase 1 is fully runnable without any commercial licence. Before distributing the platform, legal review should
confirm the AGPL position for bundling k6 and Grafana images (we do not modify them).
