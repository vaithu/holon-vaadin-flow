package com.holonplatform.einvoicing.core.engine;

import com.holonplatform.einvoicing.api.ComplianceEngine;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.api.IdempotencyStore;
import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.JurisdictionProfileRegistry;
import com.holonplatform.einvoicing.api.SubmissionContext;
import com.holonplatform.einvoicing.api.SubmissionOutcome;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.InvoiceReference;
import com.holonplatform.einvoicing.core.model.StatusHistoryEntry;
import com.holonplatform.einvoicing.core.model.SubmissionRecord;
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
        this.complianceRecords = complianceRecords;
        this.transportDocuments = transportDocuments;
        this.submissions = submissions;
        this.policies = policies;
        this.profiles = profiles;
        this.idempotency = idempotency;
        this.clock = clock;
    }

    @Override
    public InvoiceComplianceRecord submitInvoiceCompliance(String tenantId, String jurisdictionCode,
            InvoiceReference invoice, String idempotencyKey) {
        IdempotencyStore.Result reserved = idempotency.reserve(tenantId, idempotencyKey);
        if (reserved.alreadyUsed()) {
            return complianceRecords.findById(tenantId, reserved.ownerId())
                    .orElseThrow(() -> new DocumentNotFoundException(tenantId, reserved.ownerId()));
        }

        CompliancePolicy policy = resolvePolicy(tenantId, jurisdictionCode, DocumentKind.INVOICE_COMPLIANCE);
        InvoiceComplianceRecord record = complianceRecords.findByInvoiceId(tenantId, invoice.invoiceId()).stream()
                .filter(r -> r.getJurisdictionCode().equals(jurisdictionCode)).findFirst()
                .orElseGet(() -> newComplianceRecord(tenantId, invoice.invoiceId(), jurisdictionCode));

        if (!policy.isRequired()) {
            applyStatus(record, ComplianceStatus.NOT_REQUIRED, null, null, policy.getVersion());
            complianceRecords.save(record);
            idempotency.record(tenantId, idempotencyKey, record.getId(), record.getStatus());
            return record;
        }

        JurisdictionProfile profile = resolveProfile(jurisdictionCode, DocumentKind.INVOICE_COMPLIANCE);
        String payload = profile.buildInvoiceCompliancePayload(invoice, policy);
        SubmissionContext context = new SubmissionContext(tenantId, jurisdictionCode,
                DocumentKind.INVOICE_COMPLIANCE, record.getId(), payload, policy.getVersion(), idempotencyKey);

        applyStatus(record, ComplianceStatus.PENDING, record.getExternalReference(), null, policy.getVersion());
        SubmissionOutcome outcome = submit(profile, context);
        recordSubmission(tenantId, DocumentKind.INVOICE_COMPLIANCE, record.getId(), idempotencyKey, payload, outcome);
        applyStatus(record, outcome.status(), outcome.externalReference(), outcome.message(), policy.getVersion());
        complianceRecords.save(record);

        idempotency.record(tenantId, idempotencyKey, record.getId(), record.getStatus());
        return record;
    }

    @Override
    public TransportDocument submitTransportDocument(String tenantId, String jurisdictionCode,
            List<InvoiceReference> invoices, String idempotencyKey) {
        IdempotencyStore.Result reserved = idempotency.reserve(tenantId, idempotencyKey);
        if (reserved.alreadyUsed()) {
            return transportDocuments.findById(tenantId, reserved.ownerId())
                    .orElseThrow(() -> new DocumentNotFoundException(tenantId, reserved.ownerId()));
        }

        CompliancePolicy policy = resolvePolicy(tenantId, jurisdictionCode, DocumentKind.TRANSPORT);
        TransportDocument document = newTransportDocument(tenantId, jurisdictionCode);
        invoices.forEach(i -> document.linkInvoice(i.invoiceId()));

        if (!policy.isRequired()) {
            applyStatus(document, ComplianceStatus.NOT_REQUIRED, null, null, policy.getVersion());
            transportDocuments.save(document);
            idempotency.record(tenantId, idempotencyKey, document.getId(), document.getStatus());
            return document;
        }

        JurisdictionProfile profile = resolveProfile(jurisdictionCode, DocumentKind.TRANSPORT);
        String payload = profile.buildTransportPayload(invoices, policy);
        SubmissionContext context = new SubmissionContext(tenantId, jurisdictionCode, DocumentKind.TRANSPORT,
                document.getId(), payload, policy.getVersion(), idempotencyKey);

        applyStatus(document, ComplianceStatus.PENDING, null, null, policy.getVersion());
        SubmissionOutcome outcome = submit(profile, context);
        recordSubmission(tenantId, DocumentKind.TRANSPORT, document.getId(), idempotencyKey, payload, outcome);
        applyStatus(document, outcome.status(), outcome.externalReference(), outcome.message(), policy.getVersion());
        transportDocuments.save(document);

        idempotency.record(tenantId, idempotencyKey, document.getId(), document.getStatus());
        return document;
    }

    @Override
    public InvoiceComplianceRecord refreshInvoiceComplianceStatus(String tenantId, String recordId) {
        InvoiceComplianceRecord record = complianceRecords.findById(tenantId, recordId)
                .orElseThrow(() -> new DocumentNotFoundException(tenantId, recordId));
        if (record.getStatus() == ComplianceStatus.NOT_REQUIRED || record.getExternalReference() == null) {
            return record;
        }
        JurisdictionProfile profile = resolveProfile(record.getJurisdictionCode(), DocumentKind.INVOICE_COMPLIANCE);
        SubmissionContext context = new SubmissionContext(tenantId, record.getJurisdictionCode(),
                DocumentKind.INVOICE_COMPLIANCE, record.getId(), null, record.getPolicyVersion(), null);
        SubmissionOutcome outcome = profile.submissionGateway().checkStatus(context, record.getExternalReference());
        recordSubmission(tenantId, DocumentKind.INVOICE_COMPLIANCE, record.getId(), null, null, outcome);
        applyStatus(record, outcome.status(), outcome.externalReference(), outcome.message(), record.getPolicyVersion());
        return complianceRecords.save(record);
    }

    @Override
    public TransportDocument refreshTransportDocumentStatus(String tenantId, String documentId) {
        TransportDocument document = transportDocuments.findById(tenantId, documentId)
                .orElseThrow(() -> new DocumentNotFoundException(tenantId, documentId));
        if (document.getStatus() == ComplianceStatus.NOT_REQUIRED || document.getExternalReference() == null) {
            return document;
        }
        JurisdictionProfile profile = resolveProfile(document.getJurisdictionCode(), DocumentKind.TRANSPORT);
        SubmissionContext context = new SubmissionContext(tenantId, document.getJurisdictionCode(),
                DocumentKind.TRANSPORT, document.getId(), null, document.getPolicyVersion(), null);
        SubmissionOutcome outcome = profile.submissionGateway().checkStatus(context, document.getExternalReference());
        recordSubmission(tenantId, DocumentKind.TRANSPORT, document.getId(), null, null, outcome);
        applyStatus(document, outcome.status(), outcome.externalReference(), outcome.message(), document.getPolicyVersion());
        return transportDocuments.save(document);
    }

    @Override
    public void linkTransportDocument(String tenantId, String complianceRecordId, String transportDocumentId) {
        InvoiceComplianceRecord record = complianceRecords.findById(tenantId, complianceRecordId)
                .orElseThrow(() -> new DocumentNotFoundException(tenantId, complianceRecordId));
        TransportDocument document = transportDocuments.findById(tenantId, transportDocumentId)
                .orElseThrow(() -> new DocumentNotFoundException(tenantId, transportDocumentId));
        record.linkTransportDocument(document.getId());
        document.linkInvoice(record.getInvoiceId());
        complianceRecords.save(record);
        transportDocuments.save(document);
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

    private void applyStatus(InvoiceComplianceRecord record, ComplianceStatus status, String externalReference,
            String note, long policyVersion) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (record.getCreatedAt() == null) {
            record.setCreatedAt(now);
        }
        record.setUpdatedAt(now);
        record.setStatus(status);
        record.setPolicyVersion(policyVersion);
        if (externalReference != null) {
            record.setExternalReference(externalReference);
        }
        record.appendStatusHistory(new StatusHistoryEntry(status, now, note));
    }

    private void applyStatus(TransportDocument document, ComplianceStatus status, String externalReference,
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
