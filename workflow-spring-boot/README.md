# holon-workflow-spring-boot-starter

Spring Boot 3 auto-configuration for the
[`holon-workflow-engine`](../holon-workflow-engine/README.md).
Wires the engine into your application from annotations on your
documents.

## What you write

```java
@SpringBootApplication
@EntityScan(basePackages = "com.holonplatform.workflow.core.persistence.jpa")
public class OrderApp {}

@Entity
@Table(name = "orders")
@RequiresApproval(stages = {
    @RequiresApproval.Stage(amountThreshold = 10000, approverRole = "manager",
                            timeoutDays = 7, escalationRole = "director"),
    @RequiresApproval.Stage(approverRole = "director")
})
public class Order extends WorkflowDocument { ... }

@Repository
public class OrderRepository extends JpaWorkflowRepository<Order> {
    public OrderRepository(EntityManager em) { super(em, Order.class); }
}

@Configuration
public class WiringConfig {
    @Bean
    public ApproverDirectory approverDirectory() {
        return new ApproverDirectory() {
            @Override public Set<String> rolesOf(String tenantId, String userId) {
                if ("manager".equals(userId)) return Set.of("manager");
                if ("director".equals(userId)) return Set.of("director");
                return Set.of();
            }
        };
    }
}
```

That's it. The starter:

- registers `JpaApprovalTaskRepository`,
  `JpaWorkflowDefinitionRepository`, `JpaWorkflowTransitionRepository`
  if absent;
- adapts Spring's `PlatformTransactionManager` to the engine's
  `TransactionRunner` SPI;
- builds one `DefaultWorkflowEngine` per `WorkflowRepository` bean
  discovered in the context;
- scans the engine's document class for `@RequiresApproval` and
  publishes the corresponding `WorkflowDefinition` at startup;
- binds `WorkflowProperties` from `holon.workflow.*` keys.

## Configuration

```yaml
holon:
  workflow:
    enabled: true                                # default
    allow-self-approval: false                   # default
    allow-complete-from-anyone: false            # default
    default-approval-timeout-days: 7
    default-tenant-id: default-tenant            # used by @RequiresApproval
```

`default-tenant-id` is the tenant id the starter publishes the
`@RequiresApproval`-derived definition under. Single-tenant apps
rarely need to override it; multi-tenant apps publish per-tenant
definitions explicitly via `engine.publishWorkflowDefinition(...)`.

## Reading the engine back out

```java
@Autowired
WorkflowAutoConfiguration.WorkflowEngines engines;

public void doStuff(Class<? extends WorkflowDocument> docClass) {
    DefaultWorkflowEngine<?> engine = engines.forDocumentClass(docClass);
    engine.submitDocument(tenantId, documentId, userId);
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

## What's NOT included

- The `@EnableWorkflow` annotation is a forward-looking marker; the
  current starter is driven by bean discovery, so it has no runtime
  effect.
- The starter does not register `ApproverDirectory` for you. The
  default (in the starter) returns empty role sets for every user —
  override in your config as needed.
- The starter does not run `escalateOverdueTasks` on a schedule —
  the engine never starts threads of its own. Wire a
  `@Scheduled` yourself, or use Spring's `@EnableScheduling` plus a
  bean that calls the engine.
- The starter does not scan for `@WorkflowAware`. Each document type
  must declare its own `JpaWorkflowRepository<T>` bean (one line of
  boilerplate).

## What's in this build

- 2 integration tests (Spring Boot + H2 + Hibernate, in-memory).
- `pom.xml` for a Spring Boot 3.2 + Java 21 build.
- `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
  so the starter is auto-discovered by Spring Boot.