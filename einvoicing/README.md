# holon-einvoicing-engine

Generic, jurisdiction-neutral engine for electronic-invoicing compliance
(registration / clearance / reporting) and goods-movement (transport /
consignment) documentation, for any app in the `holon-core` ecosystem.

**Status:** the store-agnostic core (`api`, `core.model`, `core.engine`,
`core.persistence` + `.memory`) is covered by **27 JUnit 5 tests, all
passing**, run against the in-memory repositories. The
`core.persistence.datastore` package implements the same repository SPIs
on top of the Holon `Datastore` API.

## Why this module exists

Many jurisdictions require some form of government approval, clearance or
reporting before (or after) an invoice is issued, and some separately
regulate the physical movement of goods (a transport note, waybill or
similar). The specifics — whether either is required at all, what
identifiers or formats apply, which authority is involved — vary entirely
by jurisdiction and change over time. This module makes none of those
assumptions. It ships:

- A place to track the compliance lifecycle of an invoice and of a
  goods-movement document, **independently of each other and of the
  canonical invoice itself**.
- Two small SPIs (`JurisdictionProfile`, `SubmissionGateway`) apps or
  add-on modules implement per jurisdiction.
- A versioned `CompliancePolicy` so "is this required, and under what
  rules" is configurable per tenant/jurisdiction/document kind, and
  changes safely over time.
- Full submission auditability (`SubmissionRecord`) and idempotent
  retries.

It ships **zero jurisdiction-specific behavior** — no particular country,
tax regime, identifier format (e.g. an IRN or QR code), or transport
scheme is assumed anywhere in this module.

## Design

- **Framework-agnostic core.** Zero Spring or Vaadin in the engine. The
  persistence layer is written against the Holon `Datastore` API, so the
  same code runs on the JPA Datastore, the JDBC Datastore or any other
  Holon Datastore implementation. `jakarta.persistence` is needed only at
  compile time (`provided` scope) for the mapping annotations.
- **The canonical invoice is never modeled here.** Apps hand this module
  an immutable `InvoiceReference` snapshot (number, parties, totals,
  lines) when they want compliance processing. A later edit to the
  source invoice never silently changes a submission already in flight.
- **Invoice compliance and transport documents are separate entities**
  (`InvoiceComplianceRecord`, `TransportDocument`), each with its own id,
  status and status history. Either can exist, be submitted and reach a
  terminal state with no regard for the other. A link between them
  (`linkTransportDocument`) is optional, explicit, and by-id only — never
  a required relationship, never a JPA foreign key.
- **Not every document needs a government submission.** A `CompliancePolicy`
  with `required = false` (or no policy published at all for a
  tenant/jurisdiction/kind) makes the engine return
  `ComplianceStatus.NOT_REQUIRED` immediately, without calling any
  `SubmissionGateway`. The absence of a policy is read as "not required",
  never as "assume a mandate exists".
- **Jurisdiction-specific behavior lives entirely outside this module.**
  `JurisdictionProfile` builds the submission payload and selects the
  `SubmissionGateway` that talks to the jurisdiction's system; this
  module ships no implementations beyond `NoopSubmissionGateway` (for
  jurisdictions that need no external call, and for tests). Apps register
  one `JurisdictionProfile` per jurisdiction code via a
  `JurisdictionProfileRegistry`.
- **`CompliancePolicy` is versioned**, exactly like the workflow engine's
  `WorkflowDefinition`: publishing bumps the version for a
  (tenant, jurisdiction, documentKind) triple; old versions are kept so a
  document already pinned to one (`policyVersion`) keeps using the rules
  that were active when it first submitted, immune to later republishes.
  `rulesConfig` is an opaque, jurisdiction-defined payload (e.g. JSON)
  this module never parses — only the matching `JurisdictionProfile` does.
- **Full auditability.** Every submission attempt is a new, append-only
  `SubmissionRecord` row: request payload, response payload, external
  reference, status, error message and both timestamps are preserved.
  Nothing is ever overwritten; the full submission history of a document
  is the ordered set of its `SubmissionRecord`s.
- **Idempotent retries.** Every mutating `ComplianceEngine` method accepts
  an optional `idempotencyKey`. A second call with the same
  `(tenantId, key)` pair replays the first call's result instead of
  submitting again. The default store is `InMemoryIdempotencyStore`
  (atomic `putIfAbsent`-based, 24h TTL); for multi-process deployments
  supply a `DatastoreIdempotencyStore` (backed by the `einv_idempotency`
  table, relying on its unique constraint for cross-process safety).
- **Multi-tenancy** is enforced at the repository boundary in both the
  in-memory and Datastore implementations, not left to callers to get right.
- **Entity names follow the Holon `DataTarget` convention.** Holon derives
  a bean's `DataTarget` from its lower-cased simple class name, and the
  JPA Datastore resolves that against the JPA *entity* name — so every
  entity in this module declares `@Entity(name = "<lowercasedsimpleclassname>")`.
  The `@Table` name is free to differ.
- **One fluent call to get started.** `ComplianceEngineBuilder.inMemory()`
  wires all four repositories, the jurisdiction profile registry and the
  idempotency store for you; `.withProfile(...)`/`.withPolicy(...)` register
  and publish in place, and `.build()` returns a ready `ComplianceEngine`.
  Every collaborator is still individually overridable (e.g. to swap in a
  Datastore repository), and `DefaultComplianceEngine`'s constructors remain
  available for apps that prefer to wire things explicitly.
- **The engine has no per-document-kind duplication.** `InvoiceComplianceRecord`
  and `TransportDocument` both implement `TrackedComplianceDocument`
  (status, external reference, policy version, timestamps, status history),
  so `DefaultComplianceEngine` has exactly one submission flow and one
  status-refresh flow, generic over that shape, instead of one copy per
  document kind.
- **`JurisdictionProfile` payload builders are opt-in per `DocumentKind`.**
  `buildInvoiceCompliancePayload`/`buildTransportPayload` are default
  methods; a profile only overrides the one(s) matching what it
  `supports(...)`, instead of being forced to stub out the other.
- **Persistence writes are transactional, gateway calls are not.**
  `DefaultComplianceEngine` wraps each document save and its
  `SubmissionRecord` audit row in a `TransactionRunner` (defaults to
  `TransactionRunner.NONE`, a no-op suitable for in-memory stores and
  tests); the outbound `SubmissionGateway` call always runs outside that
  boundary, so a slow or failing remote call never holds a database
  connection open. The Spring Boot starter (below) adapts this to
  `PlatformTransactionManager`.

## State model

```
                 +-- NOT_REQUIRED (terminal; policy says not required)
                 |
(new document) --+-- PENDING --+-- ACCEPTED   (terminal)
                                +-- REJECTED   (terminal)
                                +-- FAILED     (retryable: call submit again)
                                +-- CANCELLED  (terminal; app-driven)
```

`InvoiceComplianceRecord` and `TransportDocument` share this exact state
model (`ComplianceStatus`) and lifecycle shape; they differ only in what
they represent and how they link to invoices.

## Minimal usage

```java
// One fluent chain: in-memory persistence by default, plus the jurisdiction
// profile(s) and policy(ies) your app needs. Swap any repository, or the
// idempotency store, for a Datastore-backed one (see below) when you go live.
ComplianceEngine engine = ComplianceEngineBuilder.inMemory()
        .withProfile(myJurisdictionProfile)
        .withPolicy(new CompliancePolicy(tenantId, "XX", DocumentKind.INVOICE_COMPLIANCE, true, rulesJson))
        .build();

InvoiceReference invoice = new InvoiceReference(invoiceId, tenantId, "INV-0001", issueDate, "EUR",
        totalAmount, sellerTaxId, buyerTaxId, lines);

// Independent calls -- neither requires the other.
InvoiceComplianceRecord compliance = engine.submitInvoiceCompliance(tenantId, "XX", invoice, idempotencyKey);
TransportDocument transport = engine.submitTransportDocument(tenantId, "XX", List.of(invoice), idempotencyKey);

// Optional, explicit link; never required.
engine.linkTransportDocument(tenantId, compliance.getId(), transport.getId());
```

A `JurisdictionProfile` only needs to implement the payload builder(s) for the
`DocumentKind`(s) it actually `supports(...)`; the other one has a default
implementation, so a profile that only handles invoice compliance never has
to write a transport-payload stub.

For a complete, runnable implementation of a `JurisdictionProfile` and
`SubmissionGateway` — including payload building for both document kinds and
a `checkStatus` implementation — see `DemoJurisdictionProfile`,
`DemoSubmissionGateway` and `DemoJurisdictionExampleTest` under
`src/test/java/.../example`. `"DEMO"` is a fictional jurisdiction code used
only to keep the example self-contained and dependency-free; it is not tied
to any real country or authority.

For full control (e.g. wiring the Datastore repositories, a custom
`IdempotencyStore` or `Clock`), either use the builder's setters or construct
`DefaultComplianceEngine` directly:

```java
InvoiceComplianceRepository complianceRecords = new InMemoryInvoiceComplianceRepository();
TransportDocumentRepository transportDocuments = new InMemoryTransportDocumentRepository();
SubmissionRecordRepository submissions = new InMemorySubmissionRecordRepository();
CompliancePolicyRepository policies = new InMemoryCompliancePolicyRepository();
JurisdictionProfileRegistry profiles = new DefaultJurisdictionProfileRegistry();
profiles.register(myJurisdictionProfile);

ComplianceEngine engine = new DefaultComplianceEngine(
        complianceRecords, transportDocuments, submissions, policies, profiles);
```

## Database

`src/main/resources/db/holon-einvoicing/einvoicing_tables.sql` has the
five tables this library owns (`einv_compliance_policy`,
`einv_compliance_record`, `einv_transport_document`,
`einv_submission_record`, `einv_idempotency`) — copy into your Flyway
folder under your next version number. The DDL is PostgreSQL-flavored
(uses `BIGSERIAL`); a Hibernate `ddl-auto=validate` against Postgres + H2
will accept it. Your own invoice table is separate and is never touched
by this module.

## Spring Boot

Apps built on Spring Boot should use
[`holon-einvoicing-spring-boot`](../einvoicing-spring-boot/README.md)
instead of wiring the engine by hand: it auto-registers the Datastore
repositories, adapts `PlatformTransactionManager` to `TransactionRunner`,
collects `JurisdictionProfile` beans automatically, and runs a scheduled
sweep that refreshes the status of every `SUBMITTED` document.

## What's deliberately out of scope

- Any specific country's tax/transport rules, identifier formats (e.g.
  an IRN or QR code), or wire protocols — implement a `JurisdictionProfile`
  and `SubmissionGateway` for the jurisdictions you operate in.
- The canonical business invoice entity (its parties, totals, PDF
  rendering, approval workflow, ...) — stays app-owned; see
  `InvoiceReference` for the snapshot shape this module consumes.
- Scheduling in this module itself: `refreshInvoiceComplianceStatus` /
  `refreshTransportDocumentStatus` are plain methods you call. The
  Spring Boot starter adds an actual scheduled sweep on top; non-Spring
  apps call them from whatever scheduler they already have.
- Eviction of expired idempotency keys — `DatastoreIdempotencyStore`
  exposes `cutoffForEviction()` for a caller-driven cleanup job.
