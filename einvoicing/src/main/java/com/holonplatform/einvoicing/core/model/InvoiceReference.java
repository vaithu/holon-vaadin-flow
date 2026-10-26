package com.holonplatform.einvoicing.core.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Immutable, point-in-time snapshot of the canonical business invoice data a
 * jurisdiction needs to build a compliance submission. This module does
 * <strong>not</strong> own, persist or model the canonical invoice itself —
 * that remains the application's own entity (its number, parties, totals,
 * approval status, PDF rendering, ...). Apps hand this module a snapshot when
 * they want compliance processing, so a later edit to the source invoice
 * never silently changes a submission already in flight.
 *
 * @param invoiceId        the canonical invoice's own identifier, not {@code null}
 * @param tenantId         tenant the invoice belongs to, not {@code null}
 * @param documentNumber   the invoice's business document number, not {@code null}
 * @param issueDate        issue date, not {@code null}
 * @param currency         ISO 4217 currency code, not {@code null}
 * @param totalAmount      grand total, not {@code null}
 * @param sellerIdentifier seller's identifier in whatever form the app tracks it (tax id,
 *                         registration number, ...); jurisdiction profiles interpret the format
 * @param buyerIdentifier  buyer's identifier, may be {@code null} (e.g. consumer sales)
 * @param lines            invoice lines, never {@code null}
 */
public record InvoiceReference(String invoiceId, String tenantId, String documentNumber, LocalDate issueDate,
        String currency, BigDecimal totalAmount, String sellerIdentifier, String buyerIdentifier,
        List<InvoiceLineReference> lines) implements Serializable {

    public InvoiceReference {
        if (invoiceId == null || invoiceId.isBlank()) {
            throw new IllegalArgumentException("invoiceId must not be blank");
        }
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId must not be blank");
        }
        if (documentNumber == null || documentNumber.isBlank()) {
            throw new IllegalArgumentException("documentNumber must not be blank");
        }
        Objects.requireNonNull(issueDate, "issueDate must not be null");
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("currency must not be blank");
        }
        Objects.requireNonNull(totalAmount, "totalAmount must not be null");
        lines = (lines == null) ? List.of() : List.copyOf(lines);
    }
}
