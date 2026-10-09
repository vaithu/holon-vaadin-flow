package com.holonplatform.vaadin.flow.demo.workflow;

import java.math.BigDecimal;

/**
 * The demo's stand-in for your real invoice entity.
 *
 * <p>Note what the process engine does <em>not</em> hold: it never stores this object. It only
 * remembers the invoice id (as the business key) and the amount (as a process variable for the
 * "over 10,000?" decision). Everything else stays in your own tables.
 *
 * @param id        business id, also the process business key
 * @param customer  customer name
 * @param amount    invoice total
 * @param status    where the invoice is in its life; the workflow moves it
 * @param createdBy user id of the creator
 */
public record Invoice(String id, String customer, BigDecimal amount, Status status, String createdBy) {

    public enum Status {
        DRAFT, PENDING_APPROVAL, APPROVED, REJECTED
    }

    public Invoice withStatus(Status newStatus) {
        return new Invoice(id, customer, amount, newStatus, createdBy);
    }
}
