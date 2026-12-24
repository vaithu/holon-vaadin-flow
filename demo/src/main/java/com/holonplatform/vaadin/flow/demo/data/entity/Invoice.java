package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import com.holonplatform.core.beans.Identifier;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** An invoice received from a supplier, the bean behind the Invoices list, detail and new views. */
@Entity(name = "invoice")
@Table(name = "invoice", indexes = { @Index(name = "idx_invoice_number", columnList = "number"),
        @Index(name = "idx_invoice_number_id", columnList = "number, id"),
        @Index(name = "idx_invoice_status", columnList = "status") })
public class Invoice {

    public static final String STATUS_DRAFT = "Draft";
    public static final String STATUS_OPEN = "Open";
    public static final String STATUS_OVERDUE = "Overdue";
    public static final String STATUS_DISPUTED = "Disputed";
    public static final String STATUS_PAID = "Paid";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 20)
    @Column(name = "number", nullable = false, length = 20)
    private String number;

    @NotBlank(message = "Supplier is required")
    @Size(max = 120)
    @Column(name = "supplier_name", nullable = false, length = 120)
    private String supplierName;

    /** The number the supplier gave the invoice. */
    @Size(max = 40)
    @Column(name = "supplier_ref", length = 40)
    private String supplierRef;

    @NotBlank
    @Size(max = 20)
    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @NotNull(message = "Issue date is required")
    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @NotNull(message = "Due date is required")
    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @NotBlank
    @Size(max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @NotNull(message = "Amount is required")
    @DecimalMin("0.00")
    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @DecimalMin("0.00")
    @Column(name = "tax_pct", precision = 5, scale = 2)
    private BigDecimal taxPct;

    @Column(name = "total", precision = 14, scale = 2)
    private BigDecimal total;

    @Size(max = 500)
    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "last_activity")
    private Instant lastActivity;

    // Business rules. They are not named get/is, so bean introspection does not mistake them for properties.

    /** @return true while the invoice still has to be paid */
    public boolean payable() { return STATUS_OPEN.equals(status) || STATUS_OVERDUE.equals(status); }

    /** @return days until the due date, negative once it has passed */
    public long daysLeft() { return LocalDate.now().until(dueDate, ChronoUnit.DAYS); }

    /** @return true for a payable invoice whose due date has passed */
    public boolean late() { return payable() && daysLeft() < 0; }

    /** @return true for an open invoice due within a week */
    public boolean dueSoon() { return STATUS_OPEN.equals(status) && daysLeft() >= 0 && daysLeft() <= 7; }

    /** @return the due date as a short line: "due in 3d", "due today", "5d late", or the outcome of a closed invoice */
    public String dueText() {
        if (!payable()) {
            return status.toLowerCase(java.util.Locale.ROOT);
        }
        long days = daysLeft();
        return days < 0 ? -days + "d late" : days == 0 ? "due today" : "due in " + days + "d";
    }

    public Long getId() { return id; }

    public void setId(Long id) { this.id = id; }

    public String getNumber() { return number; }

    public void setNumber(String number) { this.number = number; }

    public String getSupplierName() { return supplierName; }

    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getSupplierRef() { return supplierRef; }

    public void setSupplierRef(String supplierRef) { this.supplierRef = supplierRef; }

    public String getStatus() { return status; }

    public void setStatus(String status) { this.status = status; }

    public LocalDate getIssueDate() { return issueDate; }

    public void setIssueDate(LocalDate issueDate) { this.issueDate = issueDate; }

    public LocalDate getDueDate() { return dueDate; }

    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public String getCurrency() { return currency; }

    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getAmount() { return amount; }

    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public BigDecimal getTaxPct() { return taxPct; }

    public void setTaxPct(BigDecimal taxPct) { this.taxPct = taxPct; }

    public BigDecimal getTotal() { return total; }

    public void setTotal(BigDecimal total) { this.total = total; }

    public String getNotes() { return notes; }

    public void setNotes(String notes) { this.notes = notes; }

    public Instant getLastActivity() { return lastActivity; }

    public void setLastActivity(Instant lastActivity) { this.lastActivity = lastActivity; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Invoice other && id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
