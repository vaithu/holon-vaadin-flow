# holon-workflow-engine

Generic, reusable document-workflow / approval engine for any app in the
`holon-core` ecosystem.

**Status:** the store-agnostic core (`api`, `core.model`, `core.engine`,
`core.rule`, `core.persistence` + `.memory`, `event`, `exception`, `util`,
`timeline`) is covered by **123 JUnit 5 tests, all passing**, run
against the in-memory repositories. The `core.persistence.datastore`
package implements the same repository SPIs on top of the Holon
`Datastore` API; the sibling `holon-workflow-spring-boot` runs end-to-end
against H2 + Hibernate with **2 integration tests, all passing** and an
opt-in **Postgres testcontainers** test (3 total starter tests). The
`demo` module adds **6 further integration tests** covering the full
two-stage approval round-trip through the Datastore repositories.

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
  `DatastoreIdempotencyStore` (backed by the `wf_idempotency` table) or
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
  persistence layer is written against the Holon `Datastore` API, so the
  same code runs on the JPA Datastore, the JDBC Datastore or any other
  Holon Datastore implementation. `jakarta.persistence` is needed only at
  compile time (`provided` scope) for the mapping annotations.
- **`WorkflowDocument` is a `@MappedSuperclass`.** It carries both the JPA
  mapping annotations and the Holon `@Identifier` / `@Ignore` annotations,
  so a subclass only has to declare its own columns. Declared once,
  applies to every `WorkflowDocument` subclass.
- **Entity names follow the Holon `DataTarget` convention.** Holon derives
  a bean's `DataTarget` from its lower-cased simple class name, and the
  JPA Datastore resolves that against the JPA *entity* name — so every
  document and engine entity declares
  `@Entity(name = "<lowercasedsimpleclassname>")`. The `@Table` name is
  free to differ.
- **Multi-tenancy** is enforced at the repository boundary in both the
  in-memory and Datastore implementations, not left to callers to get right.
- **Authorization** is delegated to an `AuthorizationPolicy` SPI; the
  default is safe-by-default (`completeDocument` is creator-only).
- **Stages** are first-class: a `WorkflowDefinition` is an ordered list of
  `ApprovalStage`s; documents track their current stage; stage-level
  escalation overrides per-rule escalation.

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

UI code that renders `getAvailableActions(...)` as buttons does not need
a switch over the action: `perform` dispatches for you.

```java
for (WorkflowAction action : engine.getAvailableActions(tenantId, orderId, userId)) {
    addButton(action.displayName(),
            () -> engine.perform(tenantId, orderId, userId, action, comment));
}
```

## Spring Boot starter

See [`holon-workflow-spring-boot/README.md`](../workflow-spring-boot/README.md)
for the wiring layer. With it, this is enough:

```java
@SpringBootApplication
public class OrderApp {}

// The entity name must equal the lower-cased simple class name.
@Entity(name = "order") @Table(name = "orders")
@RequiresApproval(stages = {
    @Stage(amountThreshold = 10000, approverRole = "manager"),
    @Stage(approverRole = "director")
})
public class Order extends WorkflowDocument { ... }
```

The starter finds the entity and registers a
`WorkflowRepository<Order>` and a `DefaultWorkflowEngine<Order>` for
you; inject either by its generic type.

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
- Running the escalation scheduler *in the engine* —
  `escalateOverdueTasks` is a method you call, not a background job the
  core starts. The Spring Boot starter does schedule it for you.