package com.holonplatform.einvoicing.example;

import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.api.JurisdictionProfile;
import com.holonplatform.einvoicing.api.SubmissionGateway;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceLineReference;
import com.holonplatform.einvoicing.core.model.InvoiceReference;

import java.util.List;
import java.util.StringJoiner;

/**
 * A worked, end-to-end {@link JurisdictionProfile} example for a fictional
 * jurisdiction code, {@code "DEMO"} — <strong>not</strong> a real country or
 * authority. It exists purely to show, in one small class, everything a real
 * jurisdiction add-on module needs to provide: a jurisdiction code, which
 * {@link DocumentKind}s it handles, how to turn a canonical
 * {@link InvoiceReference} (or a list of them, for a transport document) into
 * a submission payload, and which {@link SubmissionGateway} actually sends
 * it.
 * <p>
 * This profile handles <em>both</em> document kinds, to illustrate that case;
 * a profile for a jurisdiction that only mandates one of them would simply
 * omit the other {@code supports(...)}/{@code build...Payload(...)} pair and
 * rely on {@link JurisdictionProfile}'s default (throwing) implementation —
 * see {@code DefaultComplianceEngineTest.profileSupportingOnlyOneDocumentKindNeedNotImplementTheOtherPayloadBuilder}.
 * <p>
 * The payloads built here are a minimal, hand-written JSON string — real
 * profiles typically use whatever payload format the jurisdiction mandates
 * (JSON, XML, a fixed-width file, ...) and may reach for a JSON/XML library
 * to build it; this module takes no position on the payload format since it
 * treats it as opaque.
 *
 * @see DemoSubmissionGateway
 * @see DemoJurisdictionExampleTest
 */
public final class DemoJurisdictionProfile implements JurisdictionProfile {

    /** This profile's jurisdiction code. Fictional; not tied to any real country or authority. */
    public static final String JURISDICTION_CODE = "DEMO";

    private final SubmissionGateway gateway = new DemoSubmissionGateway();

    @Override
    public String jurisdictionCode() {
        return JURISDICTION_CODE;
    }

    @Override
    public boolean supports(DocumentKind documentKind) {
        return documentKind == DocumentKind.INVOICE_COMPLIANCE || documentKind == DocumentKind.TRANSPORT;
    }

    @Override
    public String buildInvoiceCompliancePayload(InvoiceReference invoice, CompliancePolicy policy) {
        StringBuilder lines = new StringBuilder();
        StringJoiner lineJoiner = new StringJoiner(",");
        for (InvoiceLineReference line : invoice.lines()) {
            lineJoiner.add("{\"description\":\"" + line.description() + "\",\"lineTotal\":" + line.lineTotal() + "}");
        }
        lines.append(lineJoiner);
        return "{\"documentNumber\":\"" + invoice.documentNumber() + "\",\"currency\":\"" + invoice.currency()
                + "\",\"totalAmount\":" + invoice.totalAmount() + ",\"seller\":\"" + invoice.sellerIdentifier()
                + "\",\"lines\":[" + lines + "]}";
    }

    @Override
    public String buildTransportPayload(List<InvoiceReference> invoices, CompliancePolicy policy) {
        StringJoiner invoiceNumbers = new StringJoiner(",");
        for (InvoiceReference invoice : invoices) {
            invoiceNumbers.add("\"" + invoice.documentNumber() + "\"");
        }
        return "{\"consignmentInvoices\":[" + invoiceNumbers + "]}";
    }

    @Override
    public SubmissionGateway submissionGateway() {
        return gateway;
    }
}
