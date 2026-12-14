# PROJECT: Enterprise Vaadin Load Testing & Performance Intelligence Platform

**Project objective:** Build a reusable, self-hosted, open-source enterprise load-testing platform for Java, Spring Boot, and Vaadin Flow SaaS applications, capable of testing workloads targeting 10,000 concurrent authenticated users performing realistic UI interactions and database-intensive business operations.

---

# 1. YOUR ROLE

Act as a Principal Performance Architect, Senior Java Engineer, Distributed Systems Architect, DevOps Engineer, and Enterprise Load Testing Specialist.

You are responsible for researching, architecting, implementing, testing, benchmarking, and documenting a production-quality load-testing platform.

This is not a demonstration project or a collection of scripts.

Build a reusable engineering platform that can test multiple independently developed Vaadin SaaS applications.

You must follow official Vaadin load-testing recommendations wherever practical rather than reinventing functionality that already exists.

Do not stop at architecture documentation. Implement the working solution incrementally.

# 2. FIXED ARCHITECTURAL DECISIONS

The following decisions are final.

| Area | Decision |
|---|---|
| Deployment | Docker / Docker Compose |
| Platform database | PostgreSQL |
| Application database | PostgreSQL initially |
| Testing scope | Vaadin UI + Backend + Database |
| UI framework | Vaadin Flow |
| Application framework | Spring Boot |
| Java baseline | Java 21+ |
| Java 25 | Evaluate compatibility |
| Primary load engine | Grafana k6 |
| UI scenario authoring | Playwright |
| Vaadin integration | Official Vaadin Playwright-to-k6 workflow |
| Monitoring | Prometheus + Grafana |
| Instrumentation | Micrometer + OpenTelemetry |
| Deployment model | Self-hosted |
| Target concurrency | 10,000 users |
| Licensing | No mandatory commercial dependencies |

Do not change these decisions without documenting a compelling technical reason and obtaining approval.

# 3. BUSINESS REQUIREMENTS

I develop SaaS applications using Vaadin Flow and Spring Boot.

My applications contain realistic enterprise business functionality:

- Complex dashboards.
- Large data grids.
- Customer management.
- Inventory management.
- Invoice management.
- Search and filtering.
- Sorting and pagination.
- Multi-step forms.
- Dialogs and notifications.
- Heavy database reads.
- Heavy database writes.
- Concurrent transactions.
- Multi-tenant operations.
- Background processing.
- Long-lived authenticated sessions.

I need to determine whether these applications can support 10,000 concurrent users while maintaining acceptable performance.

The platform must be reusable across all my Vaadin applications.

The platform must not depend on Vaadin commercial testing addons.

# 4. PRIMARY TECHNICAL REFERENCE: OFFICIAL VAADIN LOAD TESTING

Use these official documents as the primary technical references:

https://vaadin.com/docs/next/flow/testing/load-testing

https://vaadin.com/docs/next/flow/testing/load-testing/playwright

Study these documents thoroughly before implementation.

Follow the official Vaadin approach:

1. Create Playwright-based end-to-end scenarios.
2. Record actual browser interactions.
3. Generate HAR recordings.
4. Use Vaadin's supported Maven conversion workflow to convert Playwright recordings into k6 scripts.
5. Execute generated scripts using k6.
6. Collect performance metrics and validate responses.

Investigate the official components and integration mechanisms, including:

- testbench-converter-plugin
- testbench-loadtest-support
- Playwright integration
- PlaywrightHelper
- loadtest:record-playwright
- loadtest:run
- Vaadin-specific k6 script generation.

## Critical licensing requirement

My objective is to avoid paid Vaadin commercial testing addons.

Before using any official Vaadin Maven artifact:

- Verify its licensing terms.
- Verify whether a commercial subscription is required.
- Verify whether it can be used independently.
- Verify whether redistribution is permitted.
- Verify compatibility with the Vaadin versions being tested.
- Verify whether it can be integrated into a self-hosted commercial product.

Do not assume that a Maven artifact is free merely because it appears in official documentation.

If any component requires a commercial subscription, identify the exact restriction and investigate a viable open-source alternative.

Do not make the entire platform dependent on an unverified commercial component.

# 5. TECHNOLOGY ARCHITECTURE

Use the following primary technologies.

## A. Playwright

Use Playwright with JUnit 5 for authoring realistic Vaadin workflows.

Create reusable test scenarios for:

- Authentication.
- Dashboard navigation.
- Grid loading.
- Grid searching.
- Grid filtering.
- Sorting.
- Pagination.
- Dialog interactions.
- Form editing.
- Data creation.
- Data updates.
- Business transactions.

Use semantic locators and stable application selectors.

Support independent user accounts and test data.

## B. Vaadin Playwright-to-k6 conversion

Implement the official Vaadin-supported HAR conversion workflow if its licensing and compatibility are verified.

The platform must:

1. Execute Playwright tests.
2. Capture browser traffic.
3. Store HAR recordings.
4. Invoke the Vaadin converter.
5. Generate k6 scripts.
6. Validate generated scripts.
7. Store generated scripts and associated artifacts.
8. Version scenarios and recordings.
9. Make generated scripts available for distributed execution.

Investigate and validate how the converter handles:

- Dynamic session IDs.
- CSRF tokens.
- UI IDs.
- Push IDs.
- Session management.
- UIDL communication.
- Target server configuration.
- Authentication state.

Do not manually recreate Vaadin protocol handling unless there is a demonstrated limitation in the official approach.

## C. Grafana k6

Use k6 as the primary high-volume load-generation engine.

Support:

- Virtual user management.
- Constant virtual users.
- Ramping virtual users.
- Constant arrival rate.
- Ramping arrival rate.
- Stress tests.
- Spike tests.
- Soak tests.
- Custom workload stages.
- Configurable think times.
- Independent sessions.
- Configurable scenario distribution.

Clearly distinguish:

- Concurrent virtual users.
- Requests per second.
- Transactions per second.
- Authenticated Vaadin sessions.
- Real browser users.

A 10,000-user test must use a concurrency-based workload profile, not simply generate 10,000 HTTP requests.

## D. Playwright Browser Testing

k6 does not render the actual Vaadin UI.

Therefore, maintain a separate browser testing capability.

Use Playwright to validate:

- Actual UI rendering.
- Client-side JavaScript.
- Interaction responsiveness.
- Browser memory.
- Grid rendering.
- Dialog rendering.
- Frontend errors.
- Failed network requests.
- User-visible workflow completion.

Use a controlled browser-worker pool.

Do not attempt to run 10,000 simultaneous full browser instances by default.

Report protocol-level users and real browser users independently.

## E. Monitoring

Use:

- Prometheus.
- Grafana.
- OpenTelemetry Collector.
- Micrometer.
- Spring Boot Actuator.

Collect metrics across load generators, applications, databases, and infrastructure.

# 6. SYSTEM ARCHITECTURE

Build the platform using independently deployable modules.

## Module 1: Control Plane

Responsibilities:

- Application registration.
- Environment management.
- Test configuration.
- Scenario management.
- Test scheduling.
- Load profile configuration.
- Execution orchestration.
- Worker registration.
- Worker health monitoring.
- Result aggregation.
- Historical comparisons.
- Report generation.

Expose REST APIs for managing executions.

Keep orchestration independent of load generation.

## Module 2: Scenario Management

Provide reusable test scenarios.

Use a versioned YAML/JSON configuration format with Java extension interfaces for advanced workflows.

Example CRM scenario:

1. Authenticate.
2. Open dashboard.
3. Load customer grid.
4. Search customer.
5. Apply filters.
6. Open customer details.
7. Edit customer.
8. Save changes.
9. Verify successful operation.
10. Navigate to another view.

Example inventory scenario:

1. Authenticate.
2. Open inventory.
3. Search products.
4. Filter category.
5. Open product details.
6. Update inventory quantity.
7. Save transaction.
8. Verify the result.

Example invoice scenario:

1. Authenticate.
2. Open invoices.
3. Search existing invoices.
4. Create a new invoice.
5. Add line items.
6. Calculate totals.
7. Save invoice.
8. Verify successful persistence.

Support:

- Scenario weights.
- Randomized data.
- Data parameterization.
- Think times.
- Reusable steps.
- Assertions.
- Test-data preparation.
- Test-data cleanup.

Prevent all users from accessing the same records.

## Module 3: Load Execution Engine

Use k6.

Responsibilities:

- Generate virtual users.
- Execute converted Vaadin scripts.
- Coordinate workload stages.
- Distribute execution across workers.
- Collect execution metrics.
- Detect failed sessions.
- Validate transactions.
- Aggregate results.

Support 100, 500, 1,000, 2,500, 5,000, and 10,000 virtual users.

## Module 4: Browser Execution Engine

Use Playwright.

Responsibilities:

- Execute real browser scenarios.
- Manage browser workers.
- Authenticate test users.
- Validate UI workflows.
- Measure rendering and interaction performance.
- Capture browser errors.
- Collect browser metrics.

Keep browser tests independent from high-volume protocol tests.

## Module 5: Spring Boot Instrumentation

Create an optional reusable Spring Boot instrumentation library.

It must support multiple independently developed applications.

Use Micrometer and OpenTelemetry.

Collect:

- Active Vaadin sessions.
- Active UI instances.
- Session creation and destruction.
- UI request processing times.
- Server-side event processing times.
- Application service timings.
- JVM statistics.
- Thread pool utilization.
- Database operation timings.
- HTTP and WebSocket connection metrics.

Avoid modifying business logic.

Minimize production overhead.

Provide configurable instrumentation.

## Module 6: PostgreSQL Monitoring

PostgreSQL is the initial application database.

Use PostgreSQL-native monitoring facilities.

Evaluate pg_stat_statements.

Collect:

- Active connections.
- Idle connections.
- Maximum connections.
- Query execution times.
- Transaction throughput.
- Lock waits.
- Deadlocks.
- Slow queries.
- Cache hit ratio.
- Database CPU and memory.
- Disk I/O.
- Connection acquisition time.
- Transaction failures.

Support HikariCP metrics where applicable.

Design a database adapter interface for future MySQL and SQL Server support.

# 7. DATABASE ISOLATION

Maintain two distinct database environments.

## Platform PostgreSQL

Used exclusively by the load-testing platform.

Store:

- Applications.
- Environments.
- Scenarios.
- Test configurations.
- Execution records.
- Worker metadata.
- Results.
- Metrics metadata.
- Historical comparisons.
- Reports.

## Application PostgreSQL

Belongs to the application under test.

The platform may connect to this database for approved read-only monitoring and diagnostics.

Actual business operations must preferably execute through the application.

Direct database load testing must be an optional, separately identifiable diagnostic mode.

Never mix platform tables with application tables.

Never let platform monitoring significantly distort application performance measurements.

# 8. MULTI-TENANT SAAS TESTING

Support:

- Configurable tenant counts.
- Users per tenant.
- Tenant-specific data.
- Tenant workload distribution.
- Tenant-specific scenarios.
- Concurrent tenant operations.

Measure tenant isolation.

Identify noisy-neighbor problems.

Determine whether one tenant's workload negatively affects other tenants.

Validate tenant-specific authentication and authorization.

# 9. DISTRIBUTED DOCKER ARCHITECTURE

Use Docker Compose as the initial deployment mechanism.

Create independent services for:

1. Control API.
2. Platform PostgreSQL.
3. k6 load workers.
4. Playwright browser workers.
5. Prometheus.
6. Grafana.
7. OpenTelemetry Collector.
8. Reporting service, if justified.

Provide:

- Dockerfiles.
- docker-compose.yml.
- Persistent volumes.
- Environment configuration.
- Health checks.
- Resource limits.
- Restart policies.
- Container networking.
- Secure credentials.
- Worker registration.
- Worker health monitoring.

Allow multiple independent machines to run load workers.

The control plane must coordinate workers and aggregate results.

Do not require Kubernetes.

Support Docker Compose profiles for optional services.

Measure each worker's CPU, memory, network, and execution capacity.

Ensure that load generators do not become the bottleneck.

# 10. WORKLOAD CONFIGURATION

Provide reusable workload profiles.

Support:

- Gradual ramp-up.
- Constant load.
- Spike load.
- Ramp-down.
- Stress testing.
- Endurance testing.
- Custom load patterns.

Configure:

- Concurrent users.
- Ramp-up duration.
- Steady-state duration.
- Ramp-down duration.
- Think time.
- Session duration.
- Tenant distribution.
- Scenario percentages.
- Request arrival rates.

Allow users to save and reuse workload profiles.

# 11. PERFORMANCE METRICS

## Application metrics

- Average response time.
- Median response time.
- P90.
- P95.
- P99.
- Maximum response time.
- Requests per second.
- Transactions per second.
- Error percentage.
- Timeout percentage.
- Failed sessions.

## Vaadin metrics

- Active sessions.
- Active UI instances.
- Session creation time.
- UI event processing time.
- UIDL request time.
- Grid loading time.
- Server-side UI state memory.
- Push connections.

## JVM metrics

- Heap.
- Non-heap.
- Garbage collection frequency.
- Garbage collection pauses.
- Thread count.
- CPU utilization.
- Memory allocation.
- Thread contention.

## PostgreSQL metrics

- Active connections.
- Connection pool utilization.
- Query latency.
- Slow queries.
- Transaction throughput.
- Lock contention.
- Deadlocks.
- Database resource utilization.

## Infrastructure metrics

- Container CPU.
- Container memory.
- Network throughput.
- Disk I/O.
- Worker CPU.
- Worker memory.
- Worker network utilization.

# 12. PERFORMANCE INTELLIGENCE

The platform must identify likely performance bottlenecks using measured evidence.

Examples:

- Vaadin session memory exhaustion.
- Excessive server-side UI state.
- JVM heap pressure.
- Garbage collection pauses.
- Thread pool exhaustion.
- HikariCP connection pool saturation.
- PostgreSQL connection exhaustion.
- Slow SQL queries.
- Database lock contention.
- Network saturation.
- Uneven load distribution.
- Excessive frontend rendering time.

Correlate:

- k6 execution data.
- Playwright browser data.
- Application metrics.
- PostgreSQL metrics.
- Infrastructure metrics.
- Distributed traces.

Recommendations must be supported by actual measurements.

Do not generate generic performance advice without evidence.

# 13. SECURITY

Protect:

- Application credentials.
- Database credentials.
- Authentication tokens.
- Session cookies.
- Test user accounts.
- Tenant identifiers.

Use mounted Docker secrets or an appropriately secured secret-management mechanism.

Never store plaintext credentials in scenario files.

Never log passwords, session cookies, authentication tokens, or sensitive business information.

Use separate credentials for monitoring and business testing.

Provide safe defaults that prevent accidental production data destruction.

# 14. REPORTING

Generate professional HTML and JSON reports.

Include:

- Test configuration.
- Application and environment.
- Test run ID.
- Concurrent user counts.
- Tenant distribution.
- Scenario distribution.
- Ramp-up and duration.
- Throughput.
- Response-time percentiles.
- Errors.
- JVM metrics.
- Vaadin metrics.
- PostgreSQL metrics.
- Infrastructure metrics.
- Bottleneck analysis.
- Performance recommendations.
- Comparison with previous test runs.

Support historical comparisons and raw result exports.

# 15. MANDATORY VALIDATION

The platform must be validated progressively.

Test:

1. 100 users.
2. 500 users.
3. 1,000 users.
4. 2,500 users.
5. 5,000 users.
6. 10,000 users.

At every stage verify:

- Independent session establishment.
- Successful authentication.
- Valid Vaadin interactions.
- Server-side event processing.
- Actual business logic execution.
- Actual PostgreSQL operations.
- Transaction completion.
- Correct error detection.
- Accurate response-time measurement.
- Load generator health.

Clearly distinguish between:

- Protocol virtual users.
- Authenticated Vaadin sessions.
- Real browser users.
- Database transactions.

Do not claim 10,000-user support merely because k6 can create 10,000 virtual users.

Demonstrate that the generated requests exercise real Vaadin application functionality.

Never fabricate benchmark results.

# 16. DEVELOPMENT PHASES

Implement incrementally.

## Phase 1: Technical Feasibility

This is mandatory before extensive implementation.

1. Inspect the existing repository if supplied.
2. Identify Vaadin, Spring Boot, and Java versions.
3. Study the official Vaadin load-testing documentation.
4. Investigate the Playwright-to-k6 conversion workflow.
5. Verify licensing and Maven artifact requirements.
6. Create a minimal Vaadin Flow application backed by PostgreSQL if needed.
7. Write a Playwright JUnit test.
8. Authenticate.
9. Open a data grid.
10. Search and filter.
11. Open a record.
12. Update the record.
13. Save and verify the transaction.
14. Record the Playwright workflow.
15. Convert the HAR recording into a k6 script.
16. Execute with 10 virtual users.
17. Verify independent sessions.
18. Verify server-side business processing.
19. Verify actual PostgreSQL operations.

Deliver:

- Architecture document.
- Protocol investigation.
- Licensing assessment.
- Working proof of concept.
- Benchmark results.
- Technical risks.
- Implementation plan.

Do not proceed to full implementation until feasibility is demonstrated.

## Phase 2: Docker Foundation

Implement:

- Docker Compose.
- Platform PostgreSQL.
- Prometheus.
- Grafana.
- OpenTelemetry Collector.
- Service health checks.
- Persistent volumes.

## Phase 3: Control Plane

Implement:

- Application registration.
- Environment configuration.
- Scenario management.
- Test profiles.
- Test execution management.
- Worker registration.
- Result persistence.

## Phase 4: Load Engine

Implement:

- Playwright recording integration.
- Vaadin HAR conversion.
- k6 execution.
- Virtual user management.
- Workload scheduling.
- Result collection.

## Phase 5: Browser Engine

Implement:

- Playwright browser workers.
- Browser execution.
- UI validation.
- Rendering metrics.
- Browser error collection.

## Phase 6: Application Instrumentation

Implement:

- Spring Boot integration.
- Vaadin instrumentation.
- Micrometer metrics.
- OpenTelemetry tracing.
- PostgreSQL monitoring.

## Phase 7: Distributed Execution

Implement:

- Multiple k6 workers.
- Execution coordination.
- Result aggregation.
- Worker health.
- Capacity measurement.

## Phase 8: Reporting and Intelligence

Implement:

- HTML reports.
- JSON reports.
- Historical comparison.
- Bottleneck diagnosis.
- Performance recommendations.

## Phase 9: Validation

Perform:

- Progressive concurrency testing.
- Database-intensive workloads.
- Multi-tenant testing.
- Stress testing.
- Spike testing.
- Endurance testing.

Produce a final capacity report.

# 17. ENGINEERING STANDARDS

Use:

- Clean architecture.
- Modular Java design.
- Dependency injection.
- Strong typing.
- Versioned APIs.
- Structured logging.
- Automated tests.
- Docker-based integration tests.
- Explicit error handling.
- Documented configuration.

Use Java 21 as the compatibility baseline.

Evaluate Java 25 compatibility.

Avoid unnecessary dependencies.

Do not overengineer the initial release.

Keep the testing platform independent of applications being tested.

Preserve backward compatibility for scenario definitions and stored results.

# 18. REPOSITORY RULES

If I provide an existing repository:

1. Inspect its structure first.
2. Identify existing technologies and conventions.
3. Preserve existing working functionality.
4. Do not overwrite unrelated code.
5. Explain proposed modifications.
6. Implement incrementally.
7. Compile and test after every phase.
8. Report actual test output.
9. Update documentation.

If no repository exists, create a clean modular project.

# 19. REQUIRED DELIVERABLES

Deliver:

1. Complete architecture documentation.
2. Component diagrams.
3. Database schema.
4. Docker Compose deployment.
5. Java source code.
6. Playwright JUnit integration.
7. Vaadin HAR conversion integration.
8. k6 execution engine.
9. Spring Boot instrumentation library.
10. PostgreSQL monitoring.
11. Distributed load workers.
12. Scenario configuration.
13. REST APIs.
14. Reporting engine.
15. Automated tests.
16. Sample CRM workflows.
17. Sample inventory workflows.
18. Sample invoice workflows.
19. Installation documentation.
20. Developer documentation.
21. Performance validation documentation.

# 20. DEFINITION OF DONE

The platform is complete when it can:

1. Run independently using Docker Compose.
2. Register a Vaadin application.
3. Configure its PostgreSQL-backed environment.
4. Define reusable Playwright scenarios.
5. Record and convert supported Vaadin workflows.
6. Execute k6 protocol-level load tests.
7. Execute real Playwright browser tests.
8. Simulate multiple SaaS tenants.
9. Distribute workloads across multiple machines.
10. Measure actual Vaadin, Spring Boot, JVM, and PostgreSQL performance.
11. Correlate metrics and identify bottlenecks.
12. Generate detailed performance reports.
13. Compare historical test runs.
14. Demonstrate progressive validation toward 10,000 concurrent authenticated sessions.

The final product must be a reusable enterprise performance engineering platform, not merely a wrapper around k6.

# 21. IMMEDIATE INSTRUCTION

Start with Phase 1 only.

Do not generate the entire platform in one attempt.

First inspect the available repository and investigate the official Vaadin Playwright-to-k6 workflow.

Verify licensing before selecting dependencies.

Build a small working proof of concept that demonstrates:

- Real Playwright interaction.
- Vaadin HAR recording.
- k6 script generation.
- Independent virtual-user sessions.
- Actual server-side business logic execution.
- Actual PostgreSQL operations.

Provide the working implementation, test output, architecture decisions, licensing findings, and technical limitations.

Wait for my approval before starting Phase 2.

Prioritize correctness, realistic Vaadin behavior, measurable performance, affordability, and long-term reusability.
