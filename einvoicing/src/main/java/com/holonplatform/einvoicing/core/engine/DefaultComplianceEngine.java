package com.holonplatform.einvoicing.core.engine;

import com.holonplatform.einvoicing.api.ComplianceEngine;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.api.IdempotencyStore;
import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.JurisdictionProfileRegistry;
import com.holonplatform.einvoicing.api.SubmissionContext;
import com.holonplatform.einvoicing.api.SubmissionOutcome;
import com.holonplatform.einvoicing.api.TransactionRunner;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.InvoiceReference;
import com.holonplatform.einvoicing.core.model.StatusHistoryEntry;
import com.holonplatform.einvoicing.core.model.SubmissionRecord;
import com.holonplatform.einvoicing.core.model.TrackedComplianceDocument;
import com.holonplatform.einvoicing.core.model.TransportDocument;
import com.holonplatform.einvoicing.core.persistence.CompliancePolicyRepository;
import com.holonplatform.einvoicing.core.persistence.InvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.SubmissionRecordRepository;
import com.holonplatform.einvoicing.core.persistence.TransportDocumentRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryIdempotencyStore;
import com.holonplatform.einvoicing.exception.DocumentNotFoundException;
import com.holonplatform.einvoicing.exception.JurisdictionProfileNotFoundException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;

/**
 * Default, framework-agnostic {@link ComplianceEngine}.
 * <p>
 * For every submit call: (1) resolve the applicable {@link CompliancePolicy}
 * — absence of a published policy means "not required", never "assume a
 * mandate exists"; (2) when required, resolve the {@link JurisdictionProfile}
 * for the jurisdiction, build the payload and submit it through the
 * profile's {@code SubmissionGateway}; (3) persist the owning record, its
 * status history and a {@code SubmissionRecord} audit row, all pinned to the
 * policy version used. An {@code idempotencyKey} makes the whole call safe
 * to retry: a second call with the same (tenantId, key) replays the first
 * call's outcome without submitting again.
 */
public class DefaultComplianceEngine implements ComplianceEngine {

    private final InvoiceComplianceRepository complianceRecords;
    private final TransportDocumentRepository transportDocuments;
    private final SubmissionRecordRepository submissions;
    private final CompliancePolicyRepository policies;
    private final JurisdictionProfileRegistry profiles;
    private final IdempotencyStore idempotency;
    private final Clock clock;
    private final TransactionRunner tx;

    public DefaultComplianceEngine(InvoiceComplianceRepository complianceRecords,
            TransportDocumentRepository transportDocuments, SubmissionRecordRepository submissions,
            CompliancePolicyRepository policies, JurisdictionProfileRegistry profiles) {
        this(complianceRecords, transportDocuments, submissions, policies, profiles,
                new InMemoryIdempotencyStore(), Clock.systemUTC());
    }

    public DefaultComplianceEngine(InvoiceComplianceRepository complianceRecords,
            TransportDocumentRepository transportDocuments, SubmissionRecordRepository submissions,
            CompliancePolicyRepository policies, JurisdictionProfileRegistry profiles,
            IdempotencyStore idempotency, Clock clock) {
        this(complianceRecords, transportDocuments, submissions, policies, profiles, idempotency, clock,
                TransactionRunner.NONE);
    }

    /**
     * Full constructor, used by Spring-based bootstraps that need the document save and its
     * {@code SubmissionRecord} audit row to commit atomically. {@link TransactionRunner#NONE} (the
     * default used by the other constructors) is fine for in-memory stores and tests.
     */
    public DefaultComplianceEngine(InvoiceComplianceRepository complianceRecords,
            TransportDocumentRepository transportDocuments, SubmissionRecordRepository submissions,
            CompliancePolicyRepository policies, JurisdictionProfileRegistry profiles,
            IdempotencyStore idempotency, Clock clock, TransactionRunner transactionRunner) {
        this.complianceRecords = complianceRecords;
        this.transportDocuments = transportDocuments;
        this.submissions = submissions;
        this.policies = policies;
        this.profiles = profiles;
        this.idempotency = idempotency;
        this.clock = clock;
        this.tx = transactionRunner;
    }

    @Override
    public InvoiceComplianceRecord submitInvoiceCompliance(String tenantId, String jurisdictionCode,
            InvoiceReference invoice, String idempotencyKey) {
        InvoiceComplianceRecord existing = complianceRecords.findByInvoiceId(tenantId, invoice.invoiceId()).stream()
                .filter(r -> r.getJurisdictionCode().equals(jurisdictionCode)).findFirst()
                .orElseGet(() -> newComplianceRecord(tenantId, invoice.invoiceId(), jurisdictionCode));
        return submitDocument(tenantId, jurisdictionCode, DocumentKind.INVOICE_COMPLIANCE, idempotencyKey, existing,
                complianceRecords::findById, complianceRecords::save,
                (profile, policy) -> profile.buildInvoiceCompliancePayload(invoice, policy));
    }

    @Override
    public TransportDocument submitTransportDocument(String tenantId, String jurisdictionCode,
            List<InvoiceReference> invoices, String idempotencyKey) {
        TransportDocument document = newTransportDocument(tenantId, jurisdictionCode);
        invoices.forEach(i -> document.linkInvoice(i.invoiceId()));
        return submitDocument(tenantId, jurisdictionCode, DocumentKind.TRANSPORT, idempotencyKey, document,
                transportDocuments::findById, transportDocuments::save,
                (profile, policy) -> profile.buildTransportPayload(invoices, policy));
    }

    /**
     * Shared submission flow for both document kinds: reserve the idempotency key, resolve the
     * applicable policy (short-circuiting to {@code NOT_REQUIRED} when none applies), resolve the
     * jurisdiction profile, submit through its gateway, and persist the outcome. This single method
     * is what both {@link #submitInvoiceCompliance} and {@link #submitTransportDocument} delegate to,
     * so the submission/auditing/idempotency rules only need to be correct in one place.
     */
    private <T extends TrackedComplianceDocument> T submitDocument(String tenantId, String jurisdictionCode,
            DocumentKind kind, String idempotencyKey, T document,
            BiFunction<String, String, Optional<T>> findById, UnaryOperator<T> save,
            BiFunction<JurisdictionProfile, CompliancePolicy, String> buildPayload) {
        IdempotencyStore.Result reserved = idempotency.reserve(tenantId, idempotencyKey);
        if (reserved.alreadyUsed()) {
            return findById.apply(tenantId, reserved.ownerId())
                    .orElseThrow(() -> new DocumentNotFoundException(tenantId, reserved.ownerId()));
        }

        CompliancePolicy policy = resolvePolicy(tenantId, jurisdictionCode, kind);
        if (!policy.isRequired()) {
            T saved = tx.execute(() -> {
                applyStatus(document, ComplianceStatus.NOT_REQUIRED, null, null, policy.getVersion());
                return save.apply(document);
            });
            idempotency.record(tenantId, idempotencyKey, saved.getId(), saved.getStatus());
            return saved;
        }

        JurisdictionProfile profile = resolveProfile(jurisdictionCode, kind);
        String payload = buildPayload.apply(profile, policy);
        SubmissionContext context = new SubmissionContext(tenantId, jurisdictionCode, kind, document.getId(),
                payload, policy.getVersion(), idempotencyKey);

        applyStatus(document, ComplianceStatus.PENDING, document.getExternalReference(), null, policy.getVersion());
        // Outside any transaction: a slow or failing remote call must never hold a DB connection open.
        SubmissionOutcome outcome = submit(profile, context);

        T saved = tx.execute(() -> {
            recordSubmission(tenantId, kind, document.getId(), idempotencyKey, payload, outcome);
            applyStatus(document, outcome.status(), outcome.externalReference(), outcome.message(),
                    policy.getVersion());
            return save.apply(document);
        });

        idempotency.record(tenantId, idempotencyKey, saved.getId(), saved.getStatus());
        return saved;
    }

    @Override
    public InvoiceComplianceRecord refreshInvoiceComplianceStatus(String tenantId, String recordId) {
        InvoiceComplianceRecord record = complianceRecords.findById(tenantId, recordId)
                .orElseThrow(() -> new DocumentNotFoundException(tenantId, recordId));
        return refreshStatus(tenantId, record, DocumentKind.INVOICE_COMPLIANCE, complianceRecords::save);
    }

    @Override
    public TransportDocument refreshTransportDocumentStatus(String tenantId, String documentId) {
        TransportDocument document = transportDocuments.findById(tenantId, documentId)
                .orElseThrow(() -> new DocumentNotFoundException(tenantId, documentId));
        return refreshStatus(tenantId, document, DocumentKind.TRANSPORT, transportDocuments::save);
    }

    /** Shared status-polling flow for both document kinds; see {@link #submitDocument} for the rationale. */
    private <T extends TrackedComplianceDocument> T refreshStatus(String tenantId, T document, DocumentKind kind,
            UnaryOperator<T> save) {
        if (document.getStatus() == ComplianceStatus.NOT_REQUIRED || document.getExternalReference() == null) {
            return document;
        }
        JurisdictionProfile profile = resolveProfile(document.getJurisdictionCode(), kind);
        SubmissionContext context = new SubmissionContext(tenantId, document.getJurisdictionCode(), kind,
                document.getId(), null, document.getPolicyVersion(), null);
        // Outside any transaction: a slow or failing remote call must never hold a DB connection open.
        SubmissionOutcome outcome = profile.submissionGateway().checkStatus(context, document.getExternalReference());
        return tx.execute(() -> {
            recordSubmission(tenantId, kind, document.getId(), null, null, outcome);
            applyStatus(document, outcome.status(), outcome.externalReference(), outcome.message(),
                    document.getPolicyVersion());
            return save.apply(document);
        });
    }

    @Override
    public void linkTransportDocument(String tenantId, String complianceRecordId, String transportDocumentId) {
        InvoiceComplianceRecord record = complianceRecords.findById(tenantId, complianceRecordId)
                .orElseThrow(() -> new DocumentNotFoundException(tenantId, complianceRecordId));
        TransportDocument document = transportDocuments.findById(tenantId, transportDocumentId)
                .orElseThrow(() -> new DocumentNotFoundException(tenantId, transportDocumentId));
        record.linkTransportDocument(document.getId());
        document.linkInvoice(record.getInvoiceId());
        tx.execute(() -> {
            complianceRecords.save(record);
            transportDocuments.save(document);
            return null;
        });
    }

    private SubmissionOutcome submit(JurisdictionProfile profile, SubmissionContext context) {
        try {
            return profile.submissionGateway().submit(context);
        } catch (RuntimeException e) {
            return SubmissionOutcome.failed(e.getMessage());
        }
    }

    private CompliancePolicy resolvePolicy(String tenantId, String jurisdictionCode, DocumentKind kind) {
        return policies.findLatest(tenantId, jurisdictionCode, kind)
                .orElseGet(() -> CompliancePolicy.notRequired(tenantId, jurisdictionCode, kind));
    }

    private JurisdictionProfile resolveProfile(String jurisdictionCode, DocumentKind kind) {
        JurisdictionProfile profile = profiles.find(jurisdictionCode)
                .filter(p -> p.supports(kind))
                .orElseThrow(() -> new JurisdictionProfileNotFoundException(jurisdictionCode));
        return profile;
    }

    private void recordSubmission(String tenantId, DocumentKind ownerKind, String ownerId, String idempotencyKey,
            String payload, SubmissionOutcome outcome) {
        SubmissionRecord submission = new SubmissionRecord();
        submission.setId(UUID.randomUUID().toString());
        submission.setTenantId(tenantId);
        submission.setOwnerKind(ownerKind);
        submission.setOwnerId(ownerId);
        submission.setIdempotencyKey(idempotencyKey);
        submission.setAttempt(submissions.findByOwner(tenantId, ownerKind, ownerId).size() + 1);
        submission.setRequestPayload(payload);
        submission.setResponsePayload(outcome.responsePayload());
        submission.setExternalReference(outcome.externalReference());
        submission.setStatus(outcome.status());
        submission.setErrorMessage(outcome.message());
        LocalDateTime now = LocalDateTime.now(clock);
        submission.setRequestedAt(now);
        submission.setRespondedAt(now);
        submissions.save(submission);
    }

    private void applyStatus(TrackedComplianceDocument document, ComplianceStatus status, String externalReference,
            String note, long policyVersion) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (document.getCreatedAt() == null) {
            document.setCreatedAt(now);
        }
        document.setUpdatedAt(now);
        document.setStatus(status);
        document.setPolicyVersion(policyVersion);
        if (externalReference != null) {
            document.setExternalReference(externalReference);
        }
        document.appendStatusHistory(new StatusHistoryEntry(status, now, note));
    }

    private InvoiceComplianceRecord newComplianceRecord(String tenantId, String invoiceId, String jurisdictionCode) {
        InvoiceComplianceRecord record = new InvoiceComplianceRecord();
        record.setId(UUID.randomUUID().toString());
        record.setTenantId(tenantId);
        record.setInvoiceId(invoiceId);
        record.setJurisdictionCode(jurisdictionCode);
        return record;
    }

    private TransportDocument newTransportDocument(String tenantId, String jurisdictionCode) {
        TransportDocument document = new TransportDocument();
        document.setId(UUID.randomUUID().toString());
        document.setTenantId(tenantId);
        document.setJurisdictionCode(jurisdictionCode);
        return document;
    }
}
