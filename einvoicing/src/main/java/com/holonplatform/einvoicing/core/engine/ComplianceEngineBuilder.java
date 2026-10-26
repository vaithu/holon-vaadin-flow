package com.holonplatform.einvoicing.core.engine;

import com.holonplatform.einvoicing.api.ComplianceEngine;
import com.holonplatform.einvoicing.api.IdempotencyStore;
import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.JurisdictionProfileRegistry;
import com.holonplatform.einvoicing.api.TransactionRunner;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.persistence.CompliancePolicyRepository;
import com.holonplatform.einvoicing.core.persistence.InvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.SubmissionRecordRepository;
import com.holonplatform.einvoicing.core.persistence.TransportDocumentRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryCompliancePolicyRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryIdempotencyStore;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryInvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemorySubmissionRecordRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryTransportDocumentRepository;

import java.time.Clock;
import java.util.Objects;

/**
 * Fluent, one-call way to assemble a {@link ComplianceEngine}. Defaults to
 * fully in-memory repositories (handy for apps that only need Datastore
 * persistence once they actually go to production, and for tests), with each
 * repository, the idempotency store and the clock individually overridable —
 * e.g. to swap in the {@code core.persistence.datastore} repositories.
 * <p>
 * This is purely a convenience over {@link DefaultComplianceEngine}'s
 * constructors: it registers jurisdiction profiles and publishes initial
 * compliance policies for you, so wiring an engine and its jurisdiction rules
 * together is a single fluent chain instead of separately constructing five
 * collaborators and calling {@code register}/{@code publish} on two of them
 * by hand.
 *
 * <pre>{@code
 * ComplianceEngine engine = ComplianceEngineBuilder.inMemory()
 *         .withProfile(myJurisdictionProfile)
 *         .withPolicy(new CompliancePolicy(tenantId, "XX", DocumentKind.INVOICE_COMPLIANCE, true, rulesJson))
 *         .build();
 * }</pre>
 */
public final class ComplianceEngineBuilder {

    private InvoiceComplianceRepository complianceRecords = new InMemoryInvoiceComplianceRepository();
    private TransportDocumentRepository transportDocuments = new InMemoryTransportDocumentRepository();
    private SubmissionRecordRepository submissions = new InMemorySubmissionRecordRepository();
    private CompliancePolicyRepository policies = new InMemoryCompliancePolicyRepository();
    private final JurisdictionProfileRegistry profiles = new DefaultJurisdictionProfileRegistry();
    private IdempotencyStore idempotency = new InMemoryIdempotencyStore();
    private Clock clock = Clock.systemUTC();
    private TransactionRunner transactionRunner = TransactionRunner.NONE;

    private ComplianceEngineBuilder() {
    }

    /** Starts a builder wired entirely with in-memory repositories. */
    public static ComplianceEngineBuilder inMemory() {
        return new ComplianceEngineBuilder();
    }

    /** Replaces the invoice-compliance repository, e.g. with a Datastore-backed one. */
    public ComplianceEngineBuilder complianceRecords(InvoiceComplianceRepository repository) {
        this.complianceRecords = Objects.requireNonNull(repository, "repository must not be null");
        return this;
    }

    /** Replaces the transport-document repository, e.g. with a Datastore-backed one. */
    public ComplianceEngineBuilder transportDocuments(TransportDocumentRepository repository) {
        this.transportDocuments = Objects.requireNonNull(repository, "repository must not be null");
        return this;
    }

    /** Replaces the submission-record (audit trail) repository, e.g. with a Datastore-backed one. */
    public ComplianceEngineBuilder submissions(SubmissionRecordRepository repository) {
        this.submissions = Objects.requireNonNull(repository, "repository must not be null");
        return this;
    }

    /** Replaces the compliance-policy repository, e.g. with a Datastore-backed one. */
    public ComplianceEngineBuilder policies(CompliancePolicyRepository repository) {
        this.policies = Objects.requireNonNull(repository, "repository must not be null");
        return this;
    }

    /** Replaces the idempotency store, e.g. with a Datastore-backed one for multi-process deployments. */
    public ComplianceEngineBuilder idempotencyStore(IdempotencyStore store) {
        this.idempotency = Objects.requireNonNull(store, "store must not be null");
        return this;
    }

    /** Replaces the clock used to timestamp status history and submission records; mainly useful for tests. */
    public ComplianceEngineBuilder clock(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        return this;
    }

    /**
     * Wraps document/audit-row persistence in a transaction, e.g. a Spring
     * {@code TransactionTemplate} adapter. Defaults to {@link TransactionRunner#NONE}, which is fine
     * for in-memory repositories and tests.
     */
    public ComplianceEngineBuilder transactionRunner(TransactionRunner transactionRunner) {
        this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner must not be null");
        return this;
    }

    /** Registers a {@link JurisdictionProfile}; call once per jurisdiction the app supports. */
    public ComplianceEngineBuilder withProfile(JurisdictionProfile profile) {
        profiles.register(profile);
        return this;
    }

    /** Publishes a {@link CompliancePolicy} so it is resolvable as soon as the engine is built. */
    public ComplianceEngineBuilder withPolicy(CompliancePolicy policy) {
        policies.publish(policy);
        return this;
    }

    /** Builds the {@link ComplianceEngine} from everything configured so far. */
    public ComplianceEngine build() {
        return new DefaultComplianceEngine(complianceRecords, transportDocuments, submissions, policies, profiles,
                idempotency, clock, transactionRunner);
    }
}
