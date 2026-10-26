# Changelog

## 12.0.1 — Holon Platform port

### Simplification pass

The framework now does the wiring itself; an application declares its
entity and little else.

- **Zero-boilerplate Spring wiring.** The starter discovers every
  `WorkflowDocument` entity in the application's packages (including
  `@EntityScan` packages) and registers a `WorkflowRepository<T>` and a
  `DefaultWorkflowEngine<T>` for each. Applications no longer write a
  `DatastoreWorkflowRepository` subclass or an engine bean; declaring
  either still wins.
- **No `@EntityScan` for engine entities.** The starter registers
  `com.holonplatform.workflow.core.persistence.datastore` for JPA
  scanning itself.
- **`documentType` is automatic.** `WorkflowDocuments.documentTypeOf`
  is the single source of truth, used by both the document and the
  definition publisher, so the two can no longer disagree (the previous
  cause of `WorkflowDefinitionException: No workflow definition
  published`). `@WorkflowAware(documentType = "...")` is now an optional
  override instead of an unused marker.
- **`WorkflowEngine.perform(...)`** dispatches a `WorkflowAction` to the
  right method, so UI code that renders `getAvailableActions` no longer
  needs a switch. `WorkflowAction` carries `displayName()` and
  `acceptsComment()`.
- **Fail fast on the entity-name rule.** `DatastoreWorkflowRepository`
  verifies at construction that the JPA entity name matches the Holon
  `DataTarget`, with a message naming both fixes, instead of failing
  later with an opaque Hibernate error.
- **Escalation is scheduled by the starter** on a daemon thread
  (`holon.workflow.escalation.enabled` / `.interval`), across every
  tenant in `holon.workflow.tenant-ids`.
- **`WorkflowTenantBinder`** lets applications whose data access is
  routed per tenant (schema-per-tenant and friends, e.g. `holon-saas`)
  bind the tenant around the starter's own background work — the
  escalation sweep and the startup definition publish — outside the
  transaction. Defaults to a pass-through.
- **A default `DocumentNumberGenerator`** is supplied (per tenant and
  document type, JVM-local).
- **Removed dead code:** the `com.holonplatform.workflow.config`
  package (duplicated by the starter) and the no-op `@EnableWorkflow`
  annotation.

### Port

Integrated into the `holon-vaadin-flow` reactor as
`com.holon-platform.workflow:holon-workflow-engine` and
`:holon-workflow-spring-boot`, with these breaking changes:

- Root package is now `com.holonplatform.workflow.*` (starter:
  `com.holonplatform.workflow.spring.boot`).
- **The raw-JPA persistence layer was replaced by a Holon `Datastore`
  one.** `core.persistence.jpa.Jpa*` → `core.persistence.datastore.Datastore*`;
  the repositories take a `Datastore`, not an `EntityManager`.
- `WorkflowDocument` is now a JPA `@MappedSuperclass` carrying its own
  mapping plus the Holon `@Identifier` / `@Ignore` annotations. The
  `orm-workflow-document-template.xml` mapping file has been **removed** —
  it is no longer needed and Holon's `BeanIntrospector` could not read it.
- Every entity must declare `@Entity(name = "<lowercasedsimpleclassname>")`,
  because that is the `DataTarget` Holon derives for the bean.
- The starter now registers every `WorkflowEventListener` bean on every
  engine it builds.

Sections below are the upstream 1.x history and describe the pre-port
API; names prefixed `Jpa` map onto their `Datastore` equivalents.

## 1.4.0 — production hardening

**Idempotency keys**

Every mutating method on `WorkflowEngine` now takes an optional
`idempotencyKey`. A call with the same `(tenantId, key)` pair is a no-op
that returns the first call's result without mutating state. The engine
uses an `IdempotencyStore` SPI; two implementations ship:

- `InMemoryIdempotencyStore` — `ConcurrentHashMap`-backed, atomic
  `putIfAbsent` reservation. Good for single-process apps and tests.
  24-hour lazy eviction.
- `JpaIdempotencyStore` — backed by the new `wf_idempotency` table. The
  `(tenant_id, idempotency_key)` UNIQUE constraint gives a
  "first writer wins" guarantee across processes.

For Redis or other shared caches, implement `IdempotencyStore` and pass
it to `DefaultWorkflowEngine.builder(...).idempotencyStore(...)`.

**Definition versioning**

`WorkflowDefinition` now has a `version` field. Republishing for the
same `(tenantId, documentType)` no longer overwrites the existing row;
it inserts a new row with version+1. Old rows are kept indefinitely so
documents pinned to an older version can still resolve.

`WorkflowDocument.getPinnedDefinitionVersion()` is set on the first
`submitDocument` and never changes. Every later operation looks up the
pinned version specifically — a republish cannot break an in-flight
document, even if it removes rules or renames stages.

The repository gains `findByVersion(tenantId, documentType, version)`.

**Schema additions**

```sql
ALTER TABLE wf_definition ADD COLUMN definition_version BIGINT NOT NULL DEFAULT 1;
ALTER TABLE wf_definition DROP CONSTRAINT uq_wf_definition;
ALTER TABLE wf_definition ADD CONSTRAINT uq_wf_definition_tenant_type_version
    UNIQUE (tenant_id, document_type, definition_version);
-- your document table:
ALTER TABLE orders ADD COLUMN pinned_definition_version BIGINT;

CREATE TABLE wf_idempotency (
    id              BIGSERIAL     PRIMARY KEY,
    tenant_id       VARCHAR(64)   NOT NULL,
    idempotency_key VARCHAR(200)  NOT NULL,
    document_id     VARCHAR(64)   NOT NULL,
    action          VARCHAR(30)   NOT NULL,
    resulting_state VARCHAR(30)   NOT NULL,
    recorded_at     TIMESTAMP     NOT NULL,
    CONSTRAINT uq_wf_idempotency_tenant_key UNIQUE (tenant_id, idempotency_key)
);
CREATE INDEX ix_wf_idempotency_recorded_at ON wf_idempotency (recorded_at);
```

Existing v1.3 rows still work: `definition_version` defaults to 1, the
`pinned_definition_version` column is nullable, and `wf_idempotency` is
new. The migration is non-breaking.

**Concurrency stress tests**

New `ConcurrencyStressTest` runs 50 documents through 8-thread
parallel submit + approve, asserts every document reaches exactly one
APPROVED state with exactly one final transition row, and asserts that
16 threads racing on the same idempotency key result in only one
mutation. All green.

**Test count: 116** (was 105). New: 4 in `IdempotencyTest`, 5 in
`DefinitionVersioningTest`, 2 in `ConcurrencyStressTest`.

**Spring Boot starter**

- Bumps to v1.4.0; the dependency on the engine is now `1.4.0-SNAPSHOT`.
- New `PostgresIntegrationTest` profile, opt-in with
  `-Dspring.profiles.active=postgres -Dpostgres.tests=true`. Spins up a
  real Postgres via Testcontainers and runs an end-to-end submit +
  approve + pinned-version check against the actual DDL. Skipped by
  default — `mvn test` continues to run only the H2-backed
  `StarterTest`.

## 1.3.0 — timeline categories

**New: `WorkflowTransition.Category` enum and per-row categorization**

Every audit row in `wf_transition` now carries a category the UI can
filter on without joining other tables. The engine records the right
category for each call site:

| Category | When the engine emits it |
|---|---|
| `SUBMISSION` | `submitDocument`, `resubmitRejectedDocument`, `returnToDraft`, `recallDocument`, `rejectDocument` |
| `APPROVAL` | Per-approver approval action (incl. partial-approval steps) |
| `STAGE_ADVANCE` | When a stage's tasks all approve and the document moves to the next stage |
| `ESCALATION` | When an overdue task is escalated to its backup role |
| `TASK_ASSIGNED` | When a new approval task is created and assigned to an approver |
| `TASK_CANCELLED` | When a pending task is cancelled (rejection, return, or escalation to a doc that no longer needs approval) |
| `COMPLETION` | Final transition into `APPROVED` or `COMPLETED` state |
| `OTHER` | Generic audit row (partial-approval "X of N done" notes, internal bookkeeping) |

The audit row also carries a nullable `taskId`, `fromStage`, and
`toStage` so the UI can render a stage-aware timeline without joining
back to `wf_approval_task`.

**New: `TimelineService` and `TimelineEntry` DTO**

```java
TimelineService svc = new TimelineService();
List<TimelineEntry> entries = svc.describe(engine.getWorkflowHistory(tenantId, documentId));
// each entry has: verb, detail, icon, occurredAt, actor, category, fromStage, toStage, taskId
```

The default mapping emits English verbs and CSS class names. Override
the mapping per-app:

```java
TimelineService svc = new TimelineService()
    .withDescriptor(t -> new TimelineService.Tri(
        "approved by " + t.getPerformedBy(),
        t.getComment(),
        "dot-approve"));
```

**Schema changes**

```sql
ALTER TABLE wf_transition ADD COLUMN category VARCHAR(30);
ALTER TABLE wf_transition ADD COLUMN task_id  VARCHAR(64);
ALTER TABLE wf_transition ADD COLUMN from_stage VARCHAR(100);
ALTER TABLE wf_transition ADD COLUMN to_stage   VARCHAR(100);
CREATE INDEX ix_wf_transition_category ON wf_transition (tenant_id, category);
```

Existing rows from v1.0/v1.1/v1.2 are read with `category = OTHER`.
The schema change is non-breaking — all new columns are nullable.

**Test count: 105** (was 101). New: 4 in `TimelineServiceTest`.

## 1.2.0 — sequential stages + Spring Boot starter

**New: ApprovalStage and multi-stage definitions**

A `WorkflowDefinition` is now an ordered list of `ApprovalStage`s. A
document advances stage-by-stage: every task in stage N must approve
before stage N+1's tasks are created. Stages are gated — `getApprovalTasks`
and `getAvailableActions` only return the current stage's tasks, so a
manager from stage 1 cannot see (or action) a stage-2 director task. New
events: `StageAdvancedEvent` (engine emits when a stage's tasks all
approve and the doc moves on). `WorkflowDocument` gained a `currentStage`
field for tracking where the document is in the chain.

```java
new WorkflowDefinition(tenantId, "po", true, List.of(
    new ApprovalStage("manager-review", List.of(
        RuleDefinition.amount("10000", "manager")),
        7, "director"),                                // optional stage escalation
    new ApprovalStage("director-signoff", List.of(
        RuleDefinition.hierarchy(2)))));
```

A stage with no matching rule is treated as a no-op step (the document
moves on to the next stage, or auto-approves if no later stage has
rules either). A single-stage definition is the default back-compat
shape: `WorkflowDefinition.singleStage(tenantId, type, approvalRequired,
List<RuleDefinition>)`.

**New: `RuleDefinition.any(approverRole)`** — always matches; useful
as the last stage in a chain when you need an approval step that doesn't
gate on any document property.

**Schema**

`wf_definition.stages_json` (TEXT) replaces `rules_json` for new rows.
The `rules_json` column is kept nullable for back-compat: legacy v1.1
rows are read by wrapping their flat rules in a single "default" stage.

`WorkflowDocument` gained `current_stage` (VARCHAR, nullable). The
or-mapped superclass template includes it.

**New: `holon-workflow-spring-boot-starter` (sibling module)**

A Spring Boot starter that consumes the engine:

```java
@SpringBootApplication
public class OrderApp {}

@Entity
@Table(name = "orders")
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

That's it. The starter:

- registers `JpaApprovalTaskRepository`,
  `JpaWorkflowDefinitionRepository`, `JpaWorkflowTransitionRepository` if
  absent;
- adapts `PlatformTransactionManager` to `TransactionRunner`;
- builds one `DefaultWorkflowEngine` per `WorkflowRepository` bean
  discovered in the context;
- reads `@RequiresApproval` on each engine's document class and
  publishes the corresponding `WorkflowDefinition` at startup;
- binds `WorkflowProperties` from `holon.workflow.*` keys
  (`allow-self-approval`, `allow-complete-from-anyone`,
  `default-approval-timeout-days`, `default-tenant-id`, `enabled`).

`@EnableWorkflow` is still documented as a marker for future expansion;
the starter does its work via `@SpringBootApplication` and bean discovery.

## 1.1.0 — production hardening

Authorization SPI + default safe-by-default policy; atomic escalation
batch; `ApprovalTask.createdBy` denormalization for fast self-approval
filter; removed dead code (`CustomRule`, `findByAssignedUser`, unused
`WorkflowProperties` fields); renamed `util.StateTransitionValidator`
→ `core.engine.BuiltInTransitions`; 92 tests total.

## 1.0.0 — initial release

Multi-tenant document workflow / approval engine, framework-agnostic
core with reference JPA and in-memory persistence implementations. 66
tests.