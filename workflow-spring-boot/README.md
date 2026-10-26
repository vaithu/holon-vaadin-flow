# holon-workflow-spring-boot

Spring Boot 4 auto-configuration for the
[`holon-workflow-engine`](../workflow/README.md).
Wires the engine into your application from annotations on your
documents, on top of a Holon `Datastore`.

## What you write

```java
@SpringBootApplication
public class OrderApp {}

// The entity name must equal the lower-cased simple class name: Holon derives
// the DataTarget from it and the JPA Datastore resolves it against the JPA
// entity name. The table name is free to differ. Get it wrong and the
// repository fails fast at startup with a message telling you both fixes.
@Entity(name = "order")
@Table(name = "orders")
@RequiresApproval(stages = {
    @RequiresApproval.Stage(amountThreshold = 10000, approverRole = "manager",
                            timeoutDays = 7, escalationRole = "director"),
    @RequiresApproval.Stage(approverRole = "director")
})
public class Order extends WorkflowDocument { ... }

@Configuration
public class WiringConfig {
    @Bean
    public ApproverDirectory approverDirectory() {
        return (tenantId, userId) -> switch (userId) {
            case "manager"  -> Set.of("manager");
            case "director" -> Set.of("director");
            default         -> Set.of();
        };
    }
}
```

That is the whole application: **one entity and one `ApproverDirectory`.**
No repository class, no engine bean, no `@EntityScan`, no scheduler.

Inject what you need by document type:

```java
@Autowired WorkflowRepository<Order> orders;     // registered for you
@Autowired DefaultWorkflowEngine<Order> engine;  // registered for you
```

## What the starter does

- **Finds your `WorkflowDocument` entities** (auto-configuration packages
  plus any `@EntityScan` packages) and, for each one, registers a
  `DatastoreWorkflowRepository<T>` and a `DefaultWorkflowEngine<T>` —
  both injectable by their generic type. Declare your own bean of either
  type and the starter stands down.
- **Registers the engine's own entities for JPA scanning**, so
  `com.holonplatform.workflow.core.persistence.datastore` never has to
  appear in your `@EntityScan`.
- Registers `DatastoreApprovalTaskRepository`,
  `DatastoreWorkflowDefinitionRepository` and
  `DatastoreWorkflowTransitionRepository` if absent, built from the
  application's `Datastore` bean.
- Adapts Spring's `PlatformTransactionManager` to the engine's
  `TransactionRunner` SPI.
- Registers every `WorkflowEventListener` bean on every engine.
- Supplies a default `DocumentNumberGenerator` (sequential per tenant
  and document type, e.g. `ORDER-000001`). It is JVM-local — replace it
  for production numbering.
- Scans each document class for `@RequiresApproval` and publishes the
  corresponding `WorkflowDefinition` at startup, for every configured
  tenant.
- **Runs escalation on a schedule** — a single daemon thread sweeps
  `escalateOverdueTasks` for every tenant and engine, each inside that
  tenant's `WorkflowTenantBinder` scope. Switch it off with
  `holon.workflow.escalation.enabled=false`.
- Binds `WorkflowProperties` from `holon.workflow.*` keys.

## Multi-tenancy

Every engine method takes `tenantId` explicitly, and the repositories
enforce it — the engine never reads it from an ambient context, so on a
request thread you simply pass what your tenant framework resolved:

```java
engine.perform(TenantContext.require().tenantId(), orderId, userId, action, comment);
```

The starter, though, works on threads with no request behind them: the
escalation sweep and the startup `@RequiresApproval` publish. If your
data access is routed per tenant — schema-per-tenant `DataSource`,
tenant-scoped `Datastore`, row-level-security session variable — bind the
tenant for those by declaring a `WorkflowTenantBinder`. With
[`holon-saas`](https://github.com/vaithu/holon-saas):

```java
@Bean
WorkflowTenantBinder workflowTenantBinder(TenantDetailsLoader loader) {
    return new WorkflowTenantBinder() {
        @Override public <T> T callInTenant(String tenantId, Supplier<T> action) {
            return TenantContextTemplate.call(loader.load(tenantId), action);
        }
    };
}
```

An anonymous class rather than a lambda, because the method is generic.
The starter binds the tenant *outside* the transaction, so the connection
is acquired with the right schema already selected.

List the tenants to sweep and publish for in `holon.workflow.tenant-ids`,
or declare a `TenantDefinitionPublisher` bean when they are only known at
runtime. Without a binder nothing changes: single-tenant apps and
discriminator-column multi-tenancy already work, since `tenantId` is
filtered in every query.

## Configuration

```yaml
holon:
  workflow:
    enabled: true                                # default
    allow-self-approval: false                   # default
    allow-complete-from-anyone: false            # default
    default-approval-timeout-days: 7
    default-tenant-id: default-tenant            # used by @RequiresApproval
    tenant-ids: [acme, globex]                   # optional; defaults to the above
    escalation:
      enabled: true                              # default
      interval: 5m                               # default
```

`default-tenant-id` is the tenant the starter publishes the
`@RequiresApproval`-derived definition under. Multi-tenant apps list
every tenant in `tenant-ids`; the definition is published once per
tenant and escalation sweeps all of them.

## Reading the engine back out

Normally you just inject `DefaultWorkflowEngine<Order>`. When the
document type is only known at runtime:

```java
@Autowired
WorkflowAutoConfiguration.WorkflowEngines engines;

public void doStuff(Class<? extends WorkflowDocument> docClass) {
    DefaultWorkflowEngine<?> engine = engines.forDocumentClass(docClass);
    engine.perform(tenantId, documentId, userId, WorkflowAction.SUBMIT, null);
}
```

`WorkflowEngines.all()` returns the full list (one per
`WorkflowRepository` bean in the context).

## `@RequiresApproval` shapes

**Single-stage, amount-gated** (the v1.1 back-compat shape):

```java
@RequiresApproval(amountThreshold = 10000, approverRole = "manager")
```

**Multi-stage**:

```java
@RequiresApproval(stages = {
    @RequiresApproval.Stage(amountThreshold = 10000, approverRole = "manager",
                            timeoutDays = 7, escalationRole = "director"),
    @RequiresApproval.Stage(approverRole = "director")
})
```

A stage with `amountThreshold = -1` (the default) generates an
`AnyRule` — matches every document and assigns the stage's
`approverRole`. A stage with a positive `amountThreshold` generates
an `AmountBasedRule`. Per-stage escalation overrides per-rule
escalation.

Stage names are auto-generated (`stage-1`, `stage-2`, …) and are what
the engine uses for `WorkflowDocument.currentStage`. Rename them via
`WorkflowDefinition` directly when you outgrow the annotation.

## Document types

A document's `documentType` — the key a `WorkflowDefinition` is
published under — is derived from the class and set automatically; the
constructor never has to touch it. Override it only when the persisted
type name must differ from the class name:

```java
@WorkflowAware(documentType = "purchase_order")
@Entity(name = "order")
public class Order extends WorkflowDocument { ... }
```

## What's NOT included

- The starter does not register a real `ApproverDirectory`. The default
  returns empty role sets for every user — supply your own.
- The default `DocumentNumberGenerator` counts in memory, per JVM.
  Replace it with a database sequence for production.

## What's in this build

- 2 integration tests (Spring Boot + H2 + Hibernate, in-memory) plus an
  opt-in Postgres Testcontainers test.
- `pom.xml` for a Spring Boot 4 + Java 25 build inside the
  `holon-vaadin-flow` reactor.
- `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
  so the starter is auto-discovered by Spring Boot.