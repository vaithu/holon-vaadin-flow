package com.holonplatform.einvoicing.core.model;

import com.holonplatform.einvoicing.api.ComplianceStatus;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * One entry in a compliance/transport document's status history. Appended,
 * never mutated or removed, so the full lifecycle of a document remains
 * auditable (see {@code InvoiceComplianceRecord#getStatusHistory()} and
 * {@code TransportDocument#getStatusHistory()}).
 *
 * @param status    the status reached
 * @param timestamp when it was reached, not {@code null}
 * @param note      optional free-text note (e.g. rejection reason), may be {@code null}
 */
public record StatusHistoryEntry(ComplianceStatus status, LocalDateTime timestamp, String note)
        implements Serializable {

    public StatusHistoryEntry {
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (timestamp == null) {
            throw new IllegalArgumentException("timestamp must not be null");
        }
    }
}
