package com.holonplatform.einvoicing;

import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.StatusHistoryEntry;
import com.holonplatform.einvoicing.core.model.SubmissionRecord;
import com.holonplatform.einvoicing.core.model.TransportDocument;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryCompliancePolicyRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryInvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemorySubmissionRecordRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryTransportDocumentRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryTest {

    @Test
    void complianceRepositoryFindByIdNeverReturnsAnotherTenantsRecord() {
        InMemoryInvoiceComplianceRepository repo = new InMemoryInvoiceComplianceRepository();
        InvoiceComplianceRecord r = newRecord(Env.T1, "inv-1");
        repo.save(r);
        assertTrue(repo.findById(Env.T2, r.getId()).isEmpty());
        assertTrue(repo.findById(Env.T1, r.getId()).isPresent());
    }

    @Test
    void complianceRepositoryReturnsIndependentCopies() {
        InMemoryInvoiceComplianceRepository repo = new InMemoryInvoiceComplianceRepository();
        InvoiceComplianceRecord r = newRecord(Env.T1, "inv-1");
        repo.save(r);

        InvoiceComplianceRecord fetched = repo.findById(Env.T1, r.getId()).orElseThrow();
        fetched.linkTransportDocument("mutated-outside");

        InvoiceComplianceRecord fetchedAgain = repo.findById(Env.T1, r.getId()).orElseThrow();
        assertTrue(fetchedAgain.getTransportDocumentIds().isEmpty(),
                "mutating a returned copy must not affect stored state");
    }

    @Test
    void complianceRepositoryFindByInvoiceIdSupportsMultipleJurisdictions() {
        InMemoryInvoiceComplianceRepository repo = new InMemoryInvoiceComplianceRepository();
        InvoiceComplianceRecord domestic = newRecord(Env.T1, "inv-1");
        domestic.setJurisdictionCode("XX");
        InvoiceComplianceRecord crossBorder = newRecord(Env.T1, "inv-1");
        crossBorder.setJurisdictionCode("YY");
        repo.save(domestic);
        repo.save(crossBorder);

        List<InvoiceComplianceRecord> found = repo.findByInvoiceId(Env.T1, "inv-1");
        assertEquals(2, found.size());
    }

    @Test
    void transportRepositoryFindByInvoiceIdFiltersByLinkedInvoices() {
        InMemoryTransportDocumentRepository repo = new InMemoryTransportDocumentRepository();
        TransportDocument doc = new TransportDocument();
        doc.setId(UUID.randomUUID().toString());
        doc.setTenantId(Env.T1);
        doc.setJurisdictionCode(Env.JURISDICTION);
        doc.setCreatedAt(LocalDateTime.now());
        doc.linkInvoice("inv-1");
        repo.save(doc);

        assertEquals(1, repo.findByInvoiceId(Env.T1, "inv-1").size());
        assertTrue(repo.findByInvoiceId(Env.T1, "inv-2").isEmpty());
    }

    @Test
    void submissionRecordRepositoryIsAppendOnlyPerAttempt() {
        InMemorySubmissionRecordRepository repo = new InMemorySubmissionRecordRepository();
        SubmissionRecord first = newSubmission(1, "key-1");
        SubmissionRecord second = newSubmission(2, "key-1");
        repo.save(first);
        repo.save(second);

        List<SubmissionRecord> attempts = repo.findByOwner(Env.T1, DocumentKind.INVOICE_COMPLIANCE, "owner-1");
        assertEquals(2, attempts.size());
    }

    @Test
    void policyRepositoryVersioningKeepsOldVersionsResolvable() {
        InMemoryCompliancePolicyRepository repo = new InMemoryCompliancePolicyRepository();
        CompliancePolicy v1 = repo.publish(new CompliancePolicy(Env.T1, Env.JURISDICTION,
                DocumentKind.INVOICE_COMPLIANCE, true, "{\"v\":1}"));
        CompliancePolicy v2 = repo.publish(new CompliancePolicy(Env.T1, Env.JURISDICTION,
                DocumentKind.INVOICE_COMPLIANCE, true, "{\"v\":2}"));

        assertEquals(1L, v1.getVersion());
        assertEquals(2L, v2.getVersion());
        assertEquals(v2, repo.findLatest(Env.T1, Env.JURISDICTION, DocumentKind.INVOICE_COMPLIANCE).orElseThrow());
        assertEquals("{\"v\":1}", repo.findVersion(Env.T1, Env.JURISDICTION, DocumentKind.INVOICE_COMPLIANCE, 1L)
                .orElseThrow().getRulesConfig());
    }

    @Test
    void policyRepositoryFindLatestIsEmptyWhenNothingPublished() {
        InMemoryCompliancePolicyRepository repo = new InMemoryCompliancePolicyRepository();
        assertTrue(repo.findLatest(Env.T1, Env.JURISDICTION, DocumentKind.TRANSPORT).isEmpty());
    }

    private static InvoiceComplianceRecord newRecord(String tenantId, String invoiceId) {
        InvoiceComplianceRecord r = new InvoiceComplianceRecord();
        r.setId(UUID.randomUUID().toString());
        r.setTenantId(tenantId);
        r.setInvoiceId(invoiceId);
        r.setJurisdictionCode(Env.JURISDICTION);
        r.setCreatedAt(LocalDateTime.now());
        r.appendStatusHistory(new StatusHistoryEntry(ComplianceStatus.PENDING, LocalDateTime.now(), null));
        return r;
    }

    private static SubmissionRecord newSubmission(int attempt, String idempotencyKey) {
        SubmissionRecord s = new SubmissionRecord();
        s.setId(UUID.randomUUID().toString());
        s.setTenantId(Env.T1);
        s.setOwnerKind(DocumentKind.INVOICE_COMPLIANCE);
        s.setOwnerId("owner-1");
        s.setIdempotencyKey(idempotencyKey);
        s.setAttempt(attempt);
        s.setStatus(ComplianceStatus.ACCEPTED);
        s.setRequestedAt(LocalDateTime.now());
        return s;
    }
}
