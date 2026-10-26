package com.holonplatform.einvoicing.spring.boot;

import com.holonplatform.einvoicing.api.ComplianceEngine;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.SubmissionContext;
import com.holonplatform.einvoicing.api.SubmissionGateway;
import com.holonplatform.einvoicing.api.SubmissionOutcome;
import com.holonplatform.einvoicing.api.TransactionRunner;
import com.holonplatform.einvoicing.core.engine.ComplianceEngineBuilder;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.InvoiceLineReference;
import com.holonplatform.einvoicing.core.model.InvoiceReference;
import com.holonplatform.einvoicing.core.persistence.InvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.TransportDocumentRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryInvoiceComplianceRepository;
import com.holonplatform.einvoicing.core.persistence.memory.InMemoryTransportDocumentRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The starter does one thing on a thread that has no inbound request behind
 * it — the status-refresh sweep. Applications routing data access per tenant
 * need the tenant bound around it, and bound <em>outside</em> the
 * transaction, so the connection is acquired with the right schema selected.
 */
class ComplianceRefreshSchedulerTest {

    private static final String TENANT = "tenant-1";
    private static final String JURISDICTION = "XX";

    /** Records the order in which the tenant scope and the transaction open. */
    private static final class RecordingBinder implements ComplianceTenantBinder {
        private final List<String> events = new ArrayList<>();

        @Override
        public <T> T callInTenant(String tenantId, Supplier<T> action) {
            events.add("bind:" + tenantId);
            try {
                return action.get();
            } finally {
                events.add("unbind:" + tenantId);
            }
        }
    }

    private static final class RecordingTransactionRunner implements TransactionRunner {
        private final List<String> events;

        RecordingTransactionRunner(List<String> events) {
            this.events = events;
        }

        @Override
        public <T> T execute(Supplier<T> work) {
            events.add("transaction");
            return work.get();
        }
    }

    private static InvoiceReference invoice(String invoiceId) {
        return new InvoiceReference(invoiceId, TENANT, "INV-" + invoiceId, LocalDate.of(2024, 1, 15), "EUR",
                new BigDecimal("121.00"), "seller-tax-id", "buyer-tax-id",
                List.of(new InvoiceLineReference("Widget", BigDecimal.ONE, new BigDecimal("100.00"),
                        new BigDecimal("21.00"), new BigDecimal("121.00"))));
    }

    /** Submits through the given gateway, leaving the status it returns (here: {@code SUBMITTED}). */
    private static JurisdictionProfile profileReturning(ComplianceStatus submitStatus, ComplianceStatus checkStatus) {
        return new JurisdictionProfile() {
            @Override
            public String jurisdictionCode() {
                return JURISDICTION;
            }

            @Override
            public boolean supports(DocumentKind documentKind) {
                return true;
            }

            @Override
            public String buildInvoiceCompliancePayload(InvoiceReference invoice, CompliancePolicy policy) {
                return "payload";
            }

            @Override
            public SubmissionGateway submissionGateway() {
                return new SubmissionGateway() {
                    @Override
                    public SubmissionOutcome submit(SubmissionContext context) {
                        return new SubmissionOutcome(submitStatus, "ext-ref-1", null, null);
                    }

                    @Override
                    public SubmissionOutcome checkStatus(SubmissionContext context, String externalReference) {
                        return new SubmissionOutcome(checkStatus, externalReference, null, null);
                    }
                };
            }
        };
    }

    @Test
    void theSweepBindsTheTenantOutsideTheTransactionAndRefreshesSubmittedRecords() {
        InvoiceComplianceRepository complianceRecords = new InMemoryInvoiceComplianceRepository();
        TransportDocumentRepository transportDocuments = new InMemoryTransportDocumentRepository();

        ComplianceEngine engine = ComplianceEngineBuilder.inMemory()
                .complianceRecords(complianceRecords)
                .transportDocuments(transportDocuments)
                .withProfile(profileReturning(ComplianceStatus.SUBMITTED, ComplianceStatus.ACCEPTED))
                .withPolicy(new CompliancePolicy(TENANT, JURISDICTION, DocumentKind.INVOICE_COMPLIANCE, true, null))
                .build();

        InvoiceComplianceRecord submitted = engine.submitInvoiceCompliance(TENANT, JURISDICTION, invoice("inv-1"));
        assertThat(submitted.getStatus()).isEqualTo(ComplianceStatus.SUBMITTED);

        RecordingBinder binder = new RecordingBinder();
        List<String> events = binder.events;
        TransactionRunner transactionRunner = new RecordingTransactionRunner(events);

        new ComplianceRefreshScheduler(engine, complianceRecords, transportDocuments, transactionRunner, binder,
                List.of(TENANT), Duration.ofMinutes(5)).run();

        assertThat(events).startsWith("bind:" + TENANT).endsWith("unbind:" + TENANT);
        assertThat(events).contains("transaction");

        InvoiceComplianceRecord refreshed = complianceRecords.findById(TENANT, submitted.getId()).orElseThrow();
        assertThat(refreshed.getStatus()).isEqualTo(ComplianceStatus.ACCEPTED);
    }

    @Test
    void aFailedTenantDoesNotStopTheRemainingOnes() {
        InvoiceComplianceRepository complianceRecords = new InMemoryInvoiceComplianceRepository();
        TransportDocumentRepository transportDocuments = new InMemoryTransportDocumentRepository();
        ComplianceEngine engine = ComplianceEngineBuilder.inMemory()
                .complianceRecords(complianceRecords)
                .transportDocuments(transportDocuments)
                .build();

        List<String> events = new ArrayList<>();
        ComplianceTenantBinder binder = new ComplianceTenantBinder() {
            @Override
            public <T> T callInTenant(String tenantId, Supplier<T> action) {
                events.add("bind:" + tenantId);
                if ("acme".equals(tenantId)) {
                    throw new IllegalStateException("tenant schema unavailable");
                }
                return action.get();
            }
        };

        new ComplianceRefreshScheduler(engine, complianceRecords, transportDocuments, TransactionRunner.NONE, binder,
                List.of("acme", "globex"), Duration.ofMinutes(5)).run();

        assertThat(events).containsExactly("bind:acme", "bind:globex");
    }

    @Test
    void theDefaultBinderJustRunsTheAction() {
        assertThat(ComplianceTenantBinder.passthrough().callInTenant(TENANT, () -> "ran")).isEqualTo("ran");

        List<String> ran = new ArrayList<>();
        ComplianceTenantBinder.passthrough().runInTenant(TENANT, () -> ran.add("ran"));
        assertThat(ran).containsExactly("ran");
    }
}
