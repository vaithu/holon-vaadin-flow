# holon-einvoicing-spring-boot

Spring Boot auto-configuration for the
[`holon-einvoicing-engine`](../einvoicing/README.md). Wires the engine
into your application from the `Datastore` bean and your own
`JurisdictionProfile` bean(s) — no repository classes, no `@EntityScan`,
no manual engine wiring.

## What you write

```java
@SpringBootApplication
public class InvoicingApp {}

@Configuration
public class JurisdictionConfig {
    @Bean
    JurisdictionProfile myJurisdiction() {
        return new MyJurisdictionProfile(); // your SubmissionGateway, your payload format
    }
}
```

Publish the policies that apply to your tenants wherever your app already
does startup work (an `ApplicationRunner`, a migration step, ...):

```java
@Bean
ApplicationRunner publishPolicies(CompliancePolicyRepository policies) {
    return args -> policies.publish(new CompliancePolicy(
            "acme", "XX", DocumentKind.INVOICE_COMPLIANCE, true, null));
}
```

Then inject and use the engine:

```java
@Autowired ComplianceEngine engine;

engine.submitInvoiceCompliance(tenantId, "XX", invoiceReference);
```

Absence of a published policy means "not required" — the engine ships no
jurisdiction rules and assumes no mandate on its own.

## What the starter does

- Registers the five Datastore repositories (`InvoiceComplianceRepository`,
  `TransportDocumentRepository`, `SubmissionRecordRepository`,
  `CompliancePolicyRepository`, `IdempotencyStore`) if absent, built from
  the application's `Datastore` bean.
- **Registers the engine's own entities for JPA scanning**, so
  `com.holonplatform.einvoicing.core.persistence.datastore` never has to
  appear in your `@EntityScan`.
- Adapts Spring's `PlatformTransactionManager` to the engine's
  `TransactionRunner` SPI, so a document save and its `SubmissionRecord`
  audit row commit atomically. The outbound `SubmissionGateway` call
  always runs outside that boundary.
- Collects every `JurisdictionProfile` bean into a
  `JurisdictionProfileRegistry` — declare the profile, nothing else.
- **Runs the status-refresh sweep on a schedule** — a single daemon
  thread polls every `SUBMITTED` compliance record and transport document
  for a status update, for every configured tenant, each inside that
  tenant's `ComplianceTenantBinder` scope. Switch it off with
  `holon.einvoicing.refresh.enabled=false`.
- Binds `EinvoicingProperties` from `holon.einvoicing.*` keys.

## Multi-tenancy

Every engine method takes `tenantId` explicitly, and the repositories
enforce it — the engine never reads it from an ambient context, so on a
request thread you simply pass what your tenant framework resolved.

The starter, though, works on a thread with no request behind it: the
status-refresh sweep. If your data access is routed per tenant —
schema-per-tenant `DataSource`, tenant-scoped `Datastore`,
row-level-security session variable — bind the tenant for that sweep by
declaring a `ComplianceTenantBinder`. With
[`holon-saas`](https://github.com/vaithu/holon-saas):

```java
@Bean
ComplianceTenantBinder complianceTenantBinder(TenantDetailsLoader loader) {
    return new ComplianceTenantBinder() {
        @Override public <T> T callInTenant(String tenantId, Supplier<T> action) {
            return TenantContextTemplate.call(loader.load(tenantId), action);
        }
    };
}
```

An anonymous class rather than a lambda, because the method is generic.
The starter binds the tenant *outside* the transaction, so the connection
is acquired with the right schema already selected.

List the tenants to sweep in `holon.einvoicing.tenant-ids`. Without a
binder nothing changes: single-tenant apps and discriminator-column
multi-tenancy already work, since `tenantId` is filtered in every query.

## Configuration

```yaml
holon:
  einvoicing:
    enabled: true                                # default
    default-tenant-id: default-tenant            # used when tenant-ids is empty
    tenant-ids: [acme, globex]                   # optional; defaults to the above
    refresh:
      enabled: true                              # default
      interval: 5m                               # default
```

## What's NOT included

- No jurisdiction rules or `JurisdictionProfile` implementation ships
  with the starter — every jurisdiction's logic is the application's own
  bean.
- The refresh sweep only polls documents already `SUBMITTED` (i.e. with
  an external reference). Resubmitting a `FAILED` document is an explicit
  application decision (new data, a corrected payload, ...), so it is not
  automated here.

## What's in this build

- 2 test classes: `ComplianceRefreshSchedulerTest` (plain JUnit, verifies
  the tenant-binder/transaction ordering and that a failing tenant
  doesn't stop the sweep) and `StarterTest` (Spring Boot + H2 +
  Hibernate, verifies the engine is usable end to end through the
  Datastore).
- `pom.xml` for a Spring Boot build inside the `holon-vaadin-flow`
  reactor.
- `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
  so the starter is auto-discovered by Spring Boot.
