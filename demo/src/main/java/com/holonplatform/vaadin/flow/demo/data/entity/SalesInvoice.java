package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.core.beans.Ignore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Invoice sent to a customer. Its lines are {@link DocumentLine}s of type {@link DocumentLine#INVOICE}; the columns,
 * taxes and discounts of the lines follow the country, the place of supply and the customer.
 */
@Entity(name = "salesinvoice")
@Table(name = "sales_invoice", indexes = @Index(name = "idx_sales_invoice_number", columnList = "number"))
public class SalesInvoice {

    public static final String STATUS_DRAFT = "Draft";
    public static final String STATUS_SENT = "Sent";
    public static final String STATUS_PAID = "Paid";
    public static final String STATUS_OVERDUE = "Overdue";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 20)
    @Column(name = "number", nullable = false, length = 20)
    private String number;

    @NotBlank(message = "Customer is required")
    @Size(max = 120)
    @Column(name = "customer_name", nullable = false, length = 120)
    private String customerName;

    @NotBlank(message = "Country is required")
    @Size(max = 2)
    @Column(name = "country", nullable = false, length = 2)
    private String country;

    /** {@code INTRA} or {@code INTER} state, for Indian GST. */
    @Size(max = 10)
    @Column(name = "place_of_supply", length = 10)
    private String placeOfSupply;

    @Size(max = 40)
    @Column(name = "po_number", length = 40)
    private String poNumber;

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

    @Size(max = 40)
    @Column(name = "payment_terms", length = 40)
    private String paymentTerms;

    /** Sum of quantity × rate. */
    @Column(name = "gross", precision = 14, scale = 2)
    private BigDecimal gross;

    /** Line and document discounts together. */
    @Column(name = "discount", precision = 14, scale = 2)
    private BigDecimal discount;

    @Column(name = "tax", precision = 14, scale = 2)
    private BigDecimal tax;

    @Column(name = "total", precision = 14, scale = 2)
    private BigDecimal total;

    @Column(name = "item_count")
    private Integer itemCount;

    @Size(max = 500)
    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "last_activity")
    private Instant lastActivity;

    /** The lines entered in the form, saved with the invoice. */
    @Ignore
    @Transient
    private List<DocumentLine> lines;

    /** Days until the due date: negative once it has passed. */
    public long daysToDue() {
        return LocalDate.now().until(dueDate, ChronoUnit.DAYS);
    }

    /** "due in 5d", "due today", "12d overdue" or "paid". */
    public String dueText() {
        if (STATUS_PAID.equals(status)) {
            return "paid";
        }
        long days = daysToDue();
        return days < 0 ? -days + "d overdue" : days == 0 ? "due today" : "due in " + days + "d";
    }

    /** True for a sent invoice past its due date. */
    public boolean late() {
        return STATUS_OVERDUE.equals(status) || STATUS_SENT.equals(status) && daysToDue() < 0;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getPlaceOfSupply() {
        return placeOfSupply;
    }

    public void setPlaceOfSupply(String placeOfSupply) {
        this.placeOfSupply = placeOfSupply;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public void setPoNumber(String poNumber) {
        this.poNumber = poNumber;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(LocalDate issueDate) {
        this.issueDate = issueDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public void setPaymentTerms(String paymentTerms) {
        this.paymentTerms = paymentTerms;
    }

    public BigDecimal getGross() {
        return gross;
    }

    public void setGross(BigDecimal gross) {
        this.gross = gross;
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public void setDiscount(BigDecimal discount) {
        this.discount = discount;
    }

    public BigDecimal getTax() {
        return tax;
    }

    public void setTax(BigDecimal tax) {
        this.tax = tax;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }

    public Integer getItemCount() {
        return itemCount;
    }

    public void setItemCount(Integer itemCount) {
        this.itemCount = itemCount;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getLastActivity() {
        return lastActivity;
    }

    public void setLastActivity(Instant lastActivity) {
        this.lastActivity = lastActivity;
    }

    public List<DocumentLine> getLines() {
        return lines;
    }

    public void setLines(List<DocumentLine> lines) {
        this.lines = lines;
    }
}
