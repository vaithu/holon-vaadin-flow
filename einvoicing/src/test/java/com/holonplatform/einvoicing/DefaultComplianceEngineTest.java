package com.holonplatform.einvoicing;

import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.SubmissionContext;
import com.holonplatform.einvoicing.api.SubmissionGateway;
import com.holonplatform.einvoicing.api.SubmissionOutcome;
import com.holonplatform.einvoicing.core.engine.DefaultComplianceEngine;
import com.holonplatform.einvoicing.core.engine.DefaultJurisdictionProfileRegistry;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.InvoiceReference;
import com.holonplatform.einvoicing.core.model.TransportDocument;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryCompliancePolicyRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryIdempotencyStore;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryInvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemorySubmissionRecordRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryTransportDocumentRepository;
import com.holonplatform.einvoicing.exception.JurisdictionProfileNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class DefaultComplianceEngineTest {

    private InMemoryInvoiceComplianceRepository complianceRecords;
    private InMemoryTransportDocumentRepository transportDocuments;
    private InMemorySubmissionRecordRepository submissions;
    private InMemoryCompliancePolicyRepository policies;
    private DefaultJurisdictionProfileRegistry profiles;
    private DefaultComplianceEngine engine;
    private AtomicInteger gatewayCalls;

    @BeforeEach
    void setUp() {
        complianceRecords = new InMemoryInvoiceComplianceRepository();
        transportDocuments = new InMemoryTransportDocumentRepository();
        submissions = new InMemorySubmissionRecordRepository();
        policies = new InMemoryCompliancePolicyRepository();
        profiles = new DefaultJurisdictionProfileRegistry();
        gatewayCalls = new AtomicInteger();
        engine = new DefaultComplianceEngine(complianceRecords, transportDocuments, submissions, policies, profiles,
                new InMemoryIdempotencyStore(), Clock.systemUTC());
    }

    @Test
    void absenceOfAPublishedPolicyMeansNotRequired() {
        InvoiceComplianceRecord record = engine.submitInvoiceCompliance(Env.T1, Env.JURISDICTION,
                Env.invoice("inv-1"));
        assertEquals(ComplianceStatus.NOT_REQUIRED, record.getStatus());
        assertEquals(0, gatewayCalls.get(), "a NOT_REQUIRED policy must never reach a gateway");
    }

    @Test
    void policyMarkedNotRequiredShortCircuitsWithoutCallingTheGateway() {
        policies.publish(CompliancePolicy.notRequired(Env.T1, Env.JURISDICTION, DocumentKind.INVOICE_COMPLIANCE));
        profiles.register(stubProfile(DocumentKind.INVOICE_COMPLIANCE));

        InvoiceComplianceRecord record = engine.submitInvoiceCompliance(Env.T1, Env.JURISDICTION,
                Env.invoice("inv-1"));

        assertEquals(ComplianceStatus.NOT_REQUIRED, record.getStatus());
        assertEquals(0, gatewayCalls.get());
    }

    @Test
    void requiredPolicySubmitsThroughTheRegisteredProfileAndRecordsTheAttempt() {
        policies.publish(new CompliancePolicy(Env.T1, Env.JURISDICTION, DocumentKind.INVOICE_COMPLIANCE,
                true, "{}"));
        profiles.register(stubProfile(DocumentKind.INVOICE_COMPLIANCE));

        InvoiceComplianceRecord record = engine.submitInvoiceCompliance(Env.T1, Env.JURISDICTION,
                Env.invoice("inv-1"));

        assertEquals(ComplianceStatus.ACCEPTED, record.getStatus());
        assertNotNull(record.getExternalReference());
        assertEquals(1, gatewayCalls.get());
        assertEquals(1L, record.getPolicyVersion());
        assertFalse(record.getStatusHistory().isEmpty());

        List<com.holonplatform.einvoicing.core.model.SubmissionRecord> attempts =
                submissions.findByOwner(Env.T1, DocumentKind.INVOICE_COMPLIANCE, record.getId());
        assertEquals(1, attempts.size());
        assertEquals("payload-for-inv-1", attempts.get(0).getRequestPayload());
    }

    @Test
    void missingJurisdictionProfileFailsClearlyWhenPolicyRequiresSubmission() {
        policies.publish(new CompliancePolicy(Env.T1, Env.JURISDICTION, DocumentKind.INVOICE_COMPLIANCE,
                true, null));
        assertThrows(JurisdictionProfileNotFoundException.class,
                () -> engine.submitInvoiceCompliance(Env.T1, Env.JURISDICTION, Env.invoice("inv-1")));
    }

    @Test
    void idempotencyKeyMakesARetriedCallReplayTheFirstOutcome() {
        policies.publish(new CompliancePolicy(Env.T1, Env.JURISDICTION, DocumentKind.INVOICE_COMPLIANCE,
                true, null));
        profiles.register(stubProfile(DocumentKind.INVOICE_COMPLIANCE));

        InvoiceComplianceRecord first = engine.submitInvoiceCompliance(Env.T1, Env.JURISDICTION,
                Env.invoice("inv-1"), "retry-key");
        InvoiceComplianceRecord replay = engine.submitInvoiceCompliance(Env.T1, Env.JURISDICTION,
                Env.invoice("inv-1"), "retry-key");

        assertEquals(first.getId(), replay.getId());
        assertEquals(1, gatewayCalls.get(), "the gateway must be called exactly once across the retry");
    }

    @Test
    void invoiceComplianceAndTransportDocumentsAreSubmittedIndependently() {
        policies.publish(new CompliancePolicy(Env.T1, Env.JURISDICTION, DocumentKind.TRANSPORT, true, null));
        profiles.register(stubProfile(DocumentKind.TRANSPORT));

        // No policy at all is published for INVOICE_COMPLIANCE, and no profile is registered for it either.
        TransportDocument document = engine.submitTransportDocument(Env.T1, Env.JURISDICTION,
                List.of(Env.invoice("inv-1")));

        assertEquals(ComplianceStatus.ACCEPTED, document.getStatus());
        assertEquals(List.of("inv-1"), document.getInvoiceIds());
    }

    @Test
    void profileSupportingOnlyOneDocumentKindNeedNotImplementTheOtherPayloadBuilder() {
        policies.publish(new CompliancePolicy(Env.T1, Env.JURISDICTION, DocumentKind.INVOICE_COMPLIANCE,
                true, null));
        // Only INVOICE_COMPLIANCE is overridden; buildTransportPayload relies on JurisdictionProfile's
        // default method, which this profile never needs because supports(TRANSPORT) is false.
        JurisdictionProfile invoiceOnlyProfile = new JurisdictionProfile() {
            @Override
            public String jurisdictionCode() {
                return Env.JURISDICTION;
            }

            @Override
            public boolean supports(DocumentKind documentKind) {
                return documentKind == DocumentKind.INVOICE_COMPLIANCE;
            }

            @Override
            public String buildInvoiceCompliancePayload(InvoiceReference invoice, CompliancePolicy policy) {
                return "payload-for-" + invoice.invoiceId();
            }

            @Override
            public SubmissionGateway submissionGateway() {
                return new SubmissionGateway() {
                    @Override
                    public SubmissionOutcome submit(SubmissionContext context) {
                        gatewayCalls.incrementAndGet();
                        return SubmissionOutcome.accepted("ext-ref-1", "ok");
                    }

                    @Override
                    public SubmissionOutcome checkStatus(SubmissionContext context, String externalReference) {
                        return SubmissionOutcome.accepted(externalReference, "ok");
                    }
                };
            }
        };
        profiles.register(invoiceOnlyProfile);

        InvoiceComplianceRecord record = engine.submitInvoiceCompliance(Env.T1, Env.JURISDICTION,
                Env.invoice("inv-1"));

        assertEquals(ComplianceStatus.ACCEPTED, record.getStatus());
    }

    @Test
    void linkingIsOptionalAndBidirectionalById() {
        InvoiceComplianceRecord record = engine.submitInvoiceCompliance(Env.T1, Env.JURISDICTION,
                Env.invoice("inv-1"));
        TransportDocument document = engine.submitTransportDocument(Env.T1, Env.JURISDICTION, List.of());

        engine.linkTransportDocument(Env.T1, record.getId(), document.getId());

        InvoiceComplianceRecord reloadedRecord = complianceRecords.findById(Env.T1, record.getId()).orElseThrow();
        TransportDocument reloadedDocument = transportDocuments.findById(Env.T1, document.getId()).orElseThrow();
        assertEquals(List.of(document.getId()), reloadedRecord.getTransportDocumentIds());
        assertEquals(List.of("inv-1"), reloadedDocument.getInvoiceIds());
    }

    private JurisdictionProfile stubProfile(DocumentKind kind) {
        SubmissionGateway gateway = new SubmissionGateway() {
            @Override
            public SubmissionOutcome submit(SubmissionContext context) {
                gatewayCalls.incrementAndGet();
                return SubmissionOutcome.accepted("ext-ref-1", "ok");
            }

            @Override
            public SubmissionOutcome checkStatus(SubmissionContext context, String externalReference) {
                return SubmissionOutcome.accepted(externalReference, "ok");
            }
        };
        return new JurisdictionProfile() {
            @Override
            public String jurisdictionCode() {
                return Env.JURISDICTION;
            }

            @Override
            public boolean supports(DocumentKind documentKind) {
                return documentKind == kind;
            }

            @Override
            public String buildInvoiceCompliancePayload(InvoiceReference invoice, CompliancePolicy policy) {
                return "payload-for-" + invoice.invoiceId();
            }

            @Override
            public String buildTransportPayload(List<InvoiceReference> invoices, CompliancePolicy policy) {
                return "payload-for-transport";
            }

            @Override
            public SubmissionGateway submissionGateway() {
                return gateway;
            }
        };
    }
}
