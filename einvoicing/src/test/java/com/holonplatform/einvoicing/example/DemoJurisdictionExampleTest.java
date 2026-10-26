package com.holonplatform.einvoicing.example;

import com.holonplatform.einvoicing.api.ComplianceEngine;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.engine.ComplianceEngineBuilder;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.InvoiceLineReference;
import com.holonplatform.einvoicing.core.model.InvoiceReference;
import com.holonplatform.einvoicing.core.model.TransportDocument;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Full walkthrough of implementing and using a {@link com.holonplatform.einvoicing.api.JurisdictionProfile}:
 * registering {@link DemoJurisdictionProfile}, publishing the two policies that make its document
 * kinds required for a tenant, submitting both an invoice-compliance record and a transport
 * document, linking them, and refreshing status — all through the public {@link ComplianceEngine}
 * API, exactly as an application would.
 */
class DemoJurisdictionExampleTest {

    private static final String TENANT = "example-tenant";

    @Test
    void submitsLinksAndRefreshesThroughTheDemoProfile() {
        ComplianceEngine engine = ComplianceEngineBuilder.inMemory()
                .withProfile(new DemoJurisdictionProfile())
                .withPolicy(new CompliancePolicy(TENANT, DemoJurisdictionProfile.JURISDICTION_CODE,
                        DocumentKind.INVOICE_COMPLIANCE, true, null))
                .withPolicy(new CompliancePolicy(TENANT, DemoJurisdictionProfile.JURISDICTION_CODE,
                        DocumentKind.TRANSPORT, true, null))
                .build();

        InvoiceReference invoice = new InvoiceReference("inv-1", TENANT, "INV-0001",
                LocalDate.of(2024, 3, 1), "EUR", new BigDecimal("121.00"), "seller-id", "buyer-id",
                List.of(new InvoiceLineReference("Widget", BigDecimal.ONE, new BigDecimal("100.00"),
                        new BigDecimal("21.00"), new BigDecimal("121.00"))));

        // Independent calls -- submitting one never requires the other.
        InvoiceComplianceRecord compliance = engine.submitInvoiceCompliance(TENANT,
                DemoJurisdictionProfile.JURISDICTION_CODE, invoice);
        TransportDocument transport = engine.submitTransportDocument(TENANT,
                DemoJurisdictionProfile.JURISDICTION_CODE, List.of(invoice));

        assertEquals(ComplianceStatus.ACCEPTED, compliance.getStatus());
        assertTrue(compliance.getExternalReference().startsWith("DEMO-INVOICE_COMPLIANCE-"));
        assertEquals(ComplianceStatus.ACCEPTED, transport.getStatus());
        assertTrue(transport.getExternalReference().startsWith("DEMO-TRANSPORT-"));

        // Optional, explicit link; never implied by either submission.
        engine.linkTransportDocument(TENANT, compliance.getId(), transport.getId());

        // A later status refresh replays the gateway's already-known outcome for the reference.
        InvoiceComplianceRecord refreshed = engine.refreshInvoiceComplianceStatus(TENANT, compliance.getId());
        assertEquals(ComplianceStatus.ACCEPTED, refreshed.getStatus());
        assertNotNull(refreshed.getStatusHistory());
        assertTrue(refreshed.getStatusHistory().size() >= 1);
    }
}
