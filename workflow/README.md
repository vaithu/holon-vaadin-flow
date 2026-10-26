# holon-workflow-engine

Generic, reusable document-workflow / approval engine for any app in the
`holon-core` ecosystem.

**Status:** the JPA-free core (`api`, `core.model`, `core.engine`,
`core.rule`, `core.persistence` + `.memory`, `event`, `exception`, `util`,
`config`, `timeline`) compiles clean (`javac --release 21 -Xlint:all`)
and is covered by **116 JUnit 5 tests, all passing**, run against the
in-memory repositories. The `core.persistence.jpa` package compiles
against the real `jakarta.persistence` 3.1 API; the sibling
`holon-workflow-spring-boot-starter` runs end-to-end against H2 +
Hibernate with **2 integration tests, all passing** and an opt-in
**Postgres testcontainers** test (3 total starter tests).

The starter's Postgres test exercises the engine's DDL on a real
PostgreSQL via Testcontainers. Activate with
`-Dpostgres.tests=true -Dspring.profiles.active=postgres`. It is
skipped in environments without Docker; default `mvn test` runs only
the H2 test.

## What's in 1.4 (this build)

- **Idempotency keys.** Every mutating method on `WorkflowEngine` takes
  an optional `idempotencyKey`. A call with the same `(tenantId, key)`
  pair replays the first call's result without mutating state. The
  default store is `InMemoryIdempotencyStore` (atomic
  `putIfAbsent`-based); for multi-process deployments supply a
  `JpaIdempotencyStore` (backed by the new `wf_idempotency` table) or
  your own `IdempotencyStore` implementation.
- **Definition versioning.** `WorkflowDefinition.version` is now
  persisted. Republishing inserts a new row with version+1; old rows
  are kept. `WorkflowDocument.pinnedDefinitionVersion` is set on
  first submit and never changes — in-flight documents use the
  version they started with, immune to republishes.
- **Concurrency stress tests.** New tests assert that 50 documents
  racing through 8 threads reach exactly one terminal state each, and
  that 16 threads racing on the same idempotency key result in
  exactly one mutation.
- **Postgres CI profile.** The starter ships a `PostgresIntegrationTest`
  that boots a real PostgreSQL 16 via Testcontainers and runs an
  end-to-end submit → approve → pinned-version check.
- **116 tests** in the engine (was 105), **3 tests** in the starter
  (was 2).

Full list in [CHANGELOG.md](CHANGELOG.md); migration notes in
[MIGRATION-v1-to-v3.md](MIGRATION-v1-to-v3.md).

## Design

- **Framework-agnostic core.** Zero Spring or Vaadin in the engine. The
  JPA layer uses `jakarta.persistence` (the standard API, not Spring
  Data) as a `provided`-scope dependency.
- **`WorkflowDocument` carries no JPA annotations.** Use the supplied
  `orm-workflow-document-template.xml` to map its fields (including
  `version` and `currentStage`) — declared once, applies to every
  `WorkflowDocument` subclass.
- **Multi-tenancy** is enforced at the repository boundary in both the
  in-memory and JPA implementations, not left to callers to get right.
- **Authorization** is delegated to an `AuthorizationPolicy` SPI; the
  default is safe-by-default (`completeDocument` is creator-only).
- **Stages** are first-class: a `WorkflowDefinition` is an ordered list of
  `ApprovalStage`s; documents track their current stage; stage-level
  escalation overrides per-rule escalation.
- **`config/` is Spring-shaped but Spring-free** — no annotations, so the
  core module has zero Spring dependency. Use the Spring Boot starter
  for the wiring layer.

## Database

`src/main/resources/db/holon-workflow/wf_tables.sql` has the three
tables the library owns (`wf_definition`, `wf_approval_task`,
`wf_transition`) — copy into your Flyway folder under your next
version number. The DDL is PostgreSQL-flavored (uses `BIGSERIAL`); a
Hibernate `ddl-auto=validate` against Postgres + H2 will accept it.

## State machine

```
DRAFT -> SUBMITTED -> PENDING_APPROVAL(stage=1) -> PENDING_APPROVAL(stage=2) -> ... -> APPROVED -> COMPLETED
  ^          |               |                       |
  |          v               v                       v
  +----- (return) ------ (return)              RECALLED -> DRAFT
                           |
                           v
                       REJECTED -> (resubmit) -> DRAFT
```

`submitDocument` drives `DRAFT -> SUBMITTED -> PENDING_APPROVAL(stage=1)`
in one call. The current stage's tasks are visible to its approvers;
once they all approve, the document advances (and emits a
`StageAdvancedEvent`). After the last stage, the document becomes
APPROVED. A document whose current stage has no matching rule either
skips to the next stage with matching rules, or auto-approves if no
later stage does either.

## Minimal usage

```java
DefaultWorkflowEngine<Order> engine = DefaultWorkflowEngine.builder(
                documentRepository, transitionRepository, approvalTaskRepository, definitionRepository)
        .approverDirectory(myDirectory)
        .transactionRunner(transactionTemplate)
        // .allowCompleteFromAnyone(true)        // opt in to the v2 default
        // .allowSelfApproval(true)              // opt in to creator approval
        .build();

engine.publishWorkflowDefinition(tenantId, new WorkflowDefinition(
        tenantId, "purchase_order", true, List.of(
                new ApprovalStage("manager", List.of(
                        RuleDefinition.amount("10000", "manager")
                                .withEscalation(7, "director"))),
                new ApprovalStage("director", List.of(
                        RuleDefinition.any("director"))))));

engine.submitDocument(tenantId, orderId, userId);          // creator only
engine.approveDocument(tenantId, orderId, managerId, "ok"); // only an assigned approver, advances
engine.approveDocument(tenantId, orderId, directorId, "ok"); // director approves → APPROVED
engine.escalateOverdueTasks(tenantId);                      // call from a scheduler
```

## Spring Boot starter

See [`holon-workflow-spring-boot-starter/README.md`](https://github.com/your-org/holon-workflow-spring-boot-starter)
for the wiring layer. With it, this is enough:

```java
@SpringBootApplication
public class OrderApp {}

@Entity @Table(name = "orders")
@RequiresApproval(stages = {
    @Stage(amountThreshold = 10000, approverRole = "manager"),
    @Stage(approverRole = "director")
})
public class Order extends WorkflowDocument { ... }

@Repository
public class OrderRepository extends JpaWorkflowRepository<Order> {
    public OrderRepository(EntityManager em) { super(em, Order.class); }
}
```

## Authorization

Every mutating operation calls `AuthorizationPolicy.authorize(...)`
before touching any state. The default policy denies by default for
every action; apps with different rules supply a custom
implementation:

```java
DefaultAuthorizationPolicy custom = DefaultAuthorizationPolicy.builder()
        .allowSelfApproval(true)
        .allowCompleteFromAnyone(true)
        .build();

DefaultWorkflowEngine<Order> engine = DefaultWorkflowEngine.builder(...)
        .authorizationPolicy(custom)
        .build();
```

## Running the tests

**Engine:**

```
javac --release 21 -cp jakarta.persistence-api-3.1.0.jar -d out $(find src/main/java -name '*.java')
javac --release 21 -cp "out:jakarta.persistence-api-3.1.0.jar:junit-jupiter-api.jar:..." -d out-test $(find src/test/java -name '*.java')
java -jar junit-platform-console-standalone.jar execute -cp out:out-test --scan-classpath
```

(101 tests, all passing.)

**Starter:**

```
cd holon-workflow-spring-boot-starter
mvn test
```

(2 tests, all passing. Requires Maven 3.9+ and Java 21.)

## What's deliberately out of scope

- Notification delivery (email/webhook) — subscribe a
  `WorkflowEventListener`.
- User/role/org-hierarchy resolution beyond `ApproverDirectory` — apps
  back it with their own user management.
- Running the escalation scheduler — `escalateOverdueTasks` is a
  method you call, not a background job the library starts.
- The `@EnableWorkflow` annotation is a forward-looking marker for
  future Spring Boot starter expansion; the current starter is
  driven by bean discovery.