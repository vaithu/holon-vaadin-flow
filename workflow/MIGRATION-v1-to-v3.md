# Migration: 1.0 → 1.4

> **Note — 12.0.1 Holon port.** This document describes the upstream 1.x
> history and its raw-JPA persistence layer. In the Holon build the
> packages are `com.holonplatform.workflow.*`, the `Jpa*` repositories
> have been replaced by `core.persistence.datastore.Datastore*` (which
> take a `Datastore` instead of an `EntityManager`), `WorkflowDocument`
> is a self-mapping `@MappedSuperclass`, and
> `orm-workflow-document-template.xml` no longer exists. See
> [CHANGELOG.md](CHANGELOG.md) and [README.md](README.md).

This covers 1.0 → 1.1 (production hardening), 1.1 → 1.2 (stages +
starter), 1.2 → 1.3 (timeline categories), and 1.3 → 1.4 (idempotency
+ definition versioning). Engine contracts that changed; engine
behavior that did not.

This covers 1.0 → 1.1 (production hardening), 1.1 → 1.2 (stages +
starter), and 1.2 → 1.3 (timeline categories). Engine contracts that
changed; engine behavior that did not.

This covers both the 1.0 → 1.1 production hardening and the 1.1 → 1.2
stages + starter work. Engine contracts that changed; engine behavior
that did not.

## 1. `WorkflowEngine` constructor → builder

**Before (1.0)**

```java
DefaultWorkflowEngine<Order> engine = new DefaultWorkflowEngine<>(
        documentRepository, transitionRepository, approvalTaskRepository,
        definitionRepository, new StateTransitionValidator(), new WorkflowEventPublisher());
```

**After (1.1 / 1.2)**

```java
DefaultWorkflowEngine<Order> engine = DefaultWorkflowEngine.builder(
        documentRepository, transitionRepository, approvalTaskRepository, definitionRepository)
        .approverDirectory(directory)
        .transactionRunner(tx)
        .ruleFactory(ruleFactory)
        .allowSelfApproval(false)
        .allowCompleteFromAnyone(false) // new default
        .defaultApprovalTimeoutDays(2)
        .build();
```

## 2. `UserRoleResolver` → `ApproverDirectory`

```java
public interface ApproverDirectory {
    Set<String> rolesOf(String tenantId, String userId);
    default Optional<String> departmentOf(String tenantId, String userId) { return Optional.empty(); }
    default Optional<String> managerOf(String tenantId, String userId) { return Optional.empty(); }
}
```

## 3. `ApprovalRuleSet` / hand-constructed rules → `RuleDefinition`

Build a `WorkflowDefinition` from `RuleDefinition` and publish:

```java
engine.publishWorkflowDefinition(tenantId,
        new WorkflowDefinition(tenantId, "purchase_order", true, List.of(
                RuleDefinition.amount("10000", "manager")
                        .withEscalation(7, "director"))));
```

For app-specific rule types, `RuleFactory.register("my-type", params -> …)`
and `RuleDefinition.custom("my-type", params)`.

## 4. `completeDocument` is creator-only by default

Opt in to the old behavior with `.allowCompleteFromAnyone(true)`.

## 5. `escalateOverdueTasks` returns `List<String>`

Was `int` (count). Now `List<String>` (escalated task IDs).

## 6. `ApprovalEscalatedEvent.userId` is now `null`

Use `event.isSystemInitiated()` (or the dedicated `getEscalatedToRole()`
/ `getOriginalTaskId()` accessors).

## 7. JPA schema changes

Two schema additions since 1.0:

- `wf_approval_task.creator_user_id` (denormalized; 1.1)
- `wf_definition.stages_json` (TEXT, nullable; 1.2)
- `wf_definition.rules_json` (kept nullable; legacy column for 1.0/1.1 rows)
- documents table: `current_stage` column (1.2) — add via the supplied
  `orm-workflow-document-template.xml` when you map your entity.

Migrations for an existing install:

```sql
-- 1.1
ALTER TABLE wf_approval_task ADD COLUMN creator_user_id VARCHAR(200);
CREATE INDEX ix_wf_task_creator ON wf_approval_task (tenant_id, creator_user_id);

-- 1.2
ALTER TABLE wf_definition ADD COLUMN stages_json TEXT;
ALTER TABLE wf_definition ALTER COLUMN rules_json DROP NOT NULL;
-- your document table: ALTER TABLE orders ADD COLUMN current_stage VARCHAR(200);
```

## 8. `escalationDays = 0` is rejected

Set it to `null` (omit the field) instead.

## 9. `CustomRule` interface removed; `findByAssignedUser` removed

Implement `com.holonplatform.workflow.api.ApprovalRule` directly if you
had `CustomRule` impls. Drop the `findByAssignedUser` method from any
custom `ApprovalTaskRepository` impls.

## 10. New in 1.2: `ApprovalStage`

`WorkflowDefinition` now carries an ordered list of `ApprovalStage`s. The
v1.1 four-arg constructor (`String, String, boolean, List<RuleDefinition>`)
still works and is equivalent to a single-stage definition wrapping those
rules. New code should use the stages-based form:

```java
new WorkflowDefinition(tenantId, "po", true, List.of(
    new ApprovalStage("manager", List.of(
        RuleDefinition.amount("10000", "manager"))),
    new ApprovalStage("director", List.of(
        RuleDefinition.any("director")))));
```

Or `WorkflowDefinition.singleStage(tenantId, type, approvalRequired,
rules)` for a one-liner that mirrors the v1.1 shape.

`WorkflowDocument.getCurrentStage()` is `null` for a single-stage
definition. After a stage's tasks approve, the engine emits a
`StageAdvancedEvent` and updates `currentStage` to the next stage's
name. After the last stage, the document moves to APPROVED and
`currentStage` is cleared.

## 11. Optional: switch to the Spring Boot starter

Replace your `@Configuration OrderWorkflowConfig` with the starter:

```xml
<dependency>
    <groupId>io.vaithu.holon</groupId>
    <artifactId>holon-workflow-spring-boot-starter</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

Then add `@EntityScan(basePackages = "com.holonplatform.workflow.core.persistence.jpa")`
to your `@SpringBootApplication`, declare your entities with
`@RequiresApproval(stages = {...})` and a matching
`JpaWorkflowRepository<Entity>` bean, and the engine is wired for you.

## What did NOT change

- All workflow events except `ApprovalEscalatedEvent` (userId → null),
  the new `StageAdvancedEvent` (v1.2), and the new categorization on
  audit rows (v1.3).
- The state machine (DRAFT → SUBMITTED → PENDING_APPROVAL → APPROVED →
  COMPLETED plus REJECT/RECALL/RETURN branches).
- `WorkflowDocument` field set, minus the addition of `currentStage` and
  the version field that landed in 1.0.
- `JpaWorkflowRepository` (no API change).
- `WorkflowCallback` / `WorkflowEventListener` API.

## 12. v1.2 → v1.3: timeline categories

`WorkflowTransition` now has 4 new fields:
`category` (`WorkflowTransition.Category`), `taskId` (nullable),
`fromStage` (nullable), `toStage` (nullable). The 9-arg constructor
from v1.2 still works; new code can use the 13-arg constructor to pass
the category explicitly. The `WorkflowExecutor` got a new
`execute(..., Category, taskId, fromStage, toStage)` overload — the
existing 4-arg `execute` still works and now defaults to `Category.OTHER`.

Existing rows in `wf_transition` keep working; the four new columns
are nullable. New rows will always populate them.

**Schema migration:**

```sql
ALTER TABLE wf_transition ADD COLUMN category VARCHAR(30);
ALTER TABLE wf_transition ADD COLUMN task_id  VARCHAR(64);
ALTER TABLE wf_transition ADD COLUMN from_stage VARCHAR(100);
ALTER TABLE wf_transition ADD COLUMN to_stage   VARCHAR(100);
CREATE INDEX ix_wf_transition_category ON wf_transition (tenant_id, category);
```

**New UI: `TimelineService`**

`com.holonplatform.workflow.core.timeline.TimelineService` maps a list of
`WorkflowTransition` rows to a list of `TimelineEntry` DTOs, ready
for direct rendering. The starter exposes it as a bean.

```java
@Autowired TimelineService svc;

List<TimelineEntry> entries = svc.describe(
    engine.getWorkflowHistory(tenantId, documentId));
// → [{verb:"submitted", actor:"alice", occurredAt:..., icon:"dot-submit",
//     category:SUBMISSION, fromStage:null, toStage:null, ...},
//    {verb:"requested approval", actor:"system", ...}, ...]
```

Default mapping produces English verbs and CSS class names. Override
per-app with `new TimelineService(yourDescriptor)`. The example Vaadin
app shows a rendered timeline in `OrderTimelineView`.

## 13. v1.3 → v1.4: idempotency + definition versioning

`WorkflowDefinition` now has a `version` (long) field. New constructors
take it explicitly; the old constructors default to 1. The
`wf_definition` table gained a `definition_version` column and a
`(tenant_id, document_type, definition_version)` UNIQUE constraint —
each save inserts a new row with the next version. Old rows are
preserved so the engine can resolve any historical version.

`WorkflowDocument` gained a `pinnedDefinitionVersion` (Long, nullable)
field that the engine sets on first `submitDocument` and never
modifies thereafter. Every later operation uses the pinned version,
not the current one. A republish can never break an in-flight
document.

Mutating methods on `WorkflowEngine` now take an optional
`idempotencyKey`. A call with the same `(tenantId, key)` pair replays
the first call's result without mutating state. The default store is
`InMemoryIdempotencyStore`; for multi-process deployments supply a
`JpaIdempotencyStore` (or your own implementation of
`IdempotencyStore`).

**Schema migration:**

```sql
-- 1.4: definition versioning
ALTER TABLE wf_definition ADD COLUMN definition_version BIGINT NOT NULL DEFAULT 1;
ALTER TABLE wf_definition DROP CONSTRAINT IF EXISTS uq_wf_definition;
ALTER TABLE wf_definition ADD CONSTRAINT uq_wf_definition_tenant_type_version
    UNIQUE (tenant_id, document_type, definition_version);
-- your document table (e.g. orders):
ALTER TABLE orders ADD COLUMN pinned_definition_version BIGINT;

-- 1.4: idempotency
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

**Engine API change (additive — no existing call sites break):**

```java
// Old calls still work, idempotencyKey defaults to null:
engine.submitDocument(tenantId, docId, userId);

// New opt-in form:
engine.submitDocument(tenantId, docId, userId, "client-request-uuid");
```

**`InMemoryWorkflowDefinitionRepository` change:**

`save(...)` now bumps the version and keeps the old version in
memory. Callers that read `findByTenantIdAndDocumentType(...)` get
the latest version; callers that need a specific version use the new
`findByVersion(...)`. The change is in-memory only; production JPA
deployments need the schema migration above.