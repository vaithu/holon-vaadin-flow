package com.holonplatform.einvoicing;

import com.holonplatform.einvoicing.api.ComplianceEngine;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.SubmissionContext;
import com.holonplatform.einvoicing.api.SubmissionGateway;
import com.holonplatform.einvoicing.api.SubmissionOutcome;
import com.holonplatform.einvoicing.core.engine.ComplianceEngineBuilder;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.InvoiceReference;
import com.holonplatform.einvoicing.core.model.TransportDocument;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies the {@link ComplianceEngineBuilder} convenience: a fully working,
 * in-memory-backed {@link ComplianceEngine} wired, profile-registered and
 * policy-published in a single fluent chain.
 */
class ComplianceEngineBuilderTest {

    @Test
    void buildsAWorkingEngineFromASingleFluentChain() {
        AtomicInteger gatewayCalls = new AtomicInteger();
        JurisdictionProfile profile = stubProfile(gatewayCalls);

        ComplianceEngine engine = ComplianceEngineBuilder.inMemory()
                .withProfile(profile)
                .withPolicy(new CompliancePolicy(Env.T1, Env.JURISDICTION, DocumentKind.INVOICE_COMPLIANCE,
                        true, null))
                .build();

        InvoiceComplianceRecord record = engine.submitInvoiceCompliance(Env.T1, Env.JURISDICTION,
                Env.invoice("inv-1"));

        assertEquals(ComplianceStatus.ACCEPTED, record.getStatus());
        assertEquals(1, gatewayCalls.get());
    }

    @Test
    void withoutAnyPublishedPolicyTheBuiltEngineStillWorksAndReturnsNotRequired() {
        ComplianceEngine engine = ComplianceEngineBuilder.inMemory().build();

        TransportDocument document = engine.submitTransportDocument(Env.T1, Env.JURISDICTION, List.of());

        assertEquals(ComplianceStatus.NOT_REQUIRED, document.getStatus());
    }

    private JurisdictionProfile stubProfile(AtomicInteger gatewayCalls) {
        return new JurisdictionProfile() {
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
    }
}
