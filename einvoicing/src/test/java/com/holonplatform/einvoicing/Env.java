package com.holonplatform.einvoicing;

import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.InvoiceLineReference;
import com.holonplatform.einvoicing.core.model.InvoiceReference;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Shared test fixtures. */
final class Env {

    static final String T1 = "tenant-1";
    static final String T2 = "tenant-2";
    static final String JURISDICTION = "XX";

    private Env() {
    }

    static InvoiceReference invoice(String invoiceId) {
        return new InvoiceReference(invoiceId, T1, "INV-" + invoiceId, LocalDate.of(2024, 1, 15), "EUR",
                new BigDecimal("121.00"), "seller-tax-id", "buyer-tax-id",
                List.of(new InvoiceLineReference("Widget", new BigDecimal("1"), new BigDecimal("100.00"),
                        new BigDecimal("21.00"), new BigDecimal("121.00"))));
    }

    static final DocumentKind INVOICE = DocumentKind.INVOICE_COMPLIANCE;
    static final DocumentKind TRANSPORT = DocumentKind.TRANSPORT;
}
