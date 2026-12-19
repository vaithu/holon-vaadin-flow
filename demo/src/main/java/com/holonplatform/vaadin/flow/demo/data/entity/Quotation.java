package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.core.beans.Ignore;
import com.holonplatform.core.i18n.Caption;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Sales quotation sent to a customer, the bean behind the Quotations list, detail and new views. The line items are
 * {@link QuotationLine}s that share its number.
 */
@Entity(name = "quotation")
@Table(name = "crm_quotation", indexes = @Index(name = "idx_crm_quotation_number", columnList = "number"))
public class Quotation {

    public static final String STATUS_DRAFT = "Draft";
    public static final String STATUS_SENT = "Sent";
    public static final String STATUS_ACCEPTED = "Accepted";
    public static final String STATUS_REJECTED = "Rejected";
    public static final String STATUS_EXPIRED = "Expired";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 20)
    @Caption("Quote")
    @Column(name = "number", nullable = false, length = 20)
    private String number;

    @NotBlank(message = "Customer is required")
    @Size(max = 120)
    @Caption("Customer")
    @Column(name = "customer_name", nullable = false, length = 120)
    private String customerName;

    @Size(max = 80)
    @Column(name = "contact", length = 80)
    private String contact;

    @Size(max = 120)
    @Column(name = "email", length = 120)
    private String email;

    @NotBlank
    @Size(max = 20)
    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @NotNull(message = "Issue date is required")
    @Caption("Issued")
    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @NotNull(message = "Valid-until date is required")
    @Caption("Valid until")
    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    @NotBlank
    @Size(max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Size(max = 40)
    @Column(name = "payment_terms", length = 40)
    private String paymentTerms;

    @Size(max = 80)
    @Column(name = "owner", length = 80)
    private String owner;

    @NotNull(message = "Estimated amount is required")
    @DecimalMin("0.00")
    @Column(name = "subtotal", nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    @DecimalMin("0.00")
    @Column(name = "discount_pct", precision = 5, scale = 2)
    private BigDecimal discountPct;

    @DecimalMin("0.00")
    @Column(name = "tax_pct", precision = 5, scale = 2)
    private BigDecimal taxPct;

    @Column(name = "total", precision = 14, scale = 2)
    private BigDecimal total;

    @Column(name = "item_count")
    private Integer itemCount;

    @Size(max = 500)
    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "last_activity")
    private Instant lastActivity;

    /** ISO country of the seller; decides the line columns and taxes. */
    @Size(max = 2)
    @Column(name = "country", length = 2)
    private String country;

    /** {@code INTRA} or {@code INTER} state, for Indian GST. */
    @Size(max = 10)
    @Column(name = "place_of_supply", length = 10)
    private String placeOfSupply;

    /** The lines entered in the form, saved with the quotation. */
    @Ignore
    @Transient
    private List<DocumentLine> lines;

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

    public List<DocumentLine> getLines() {
        return lines;
    }

    public void setLines(List<DocumentLine> lines) {
        this.lines = lines;
    }

    /** Days left to accept: negative once the validity has passed. */
    public long daysLeft() {
        return LocalDate.now().until(validUntil, ChronoUnit.DAYS);
    }

    /** True for a sent offer that expires within a week. */
    public boolean expiresSoon() {
        return STATUS_SENT.equals(status) && daysLeft() >= 0 && daysLeft() <= 7;
    }

    /** The validity as a short line: "until 6 Dec", "expires in 3d", or the outcome of a closed offer. */
    public String validity() {
        if (!STATUS_SENT.equals(status) && !STATUS_DRAFT.equals(status)) {
            return status.toLowerCase(Locale.ROOT);
        }
        if (expiresSoon()) {
            return daysLeft() == 0 ? "expires today" : "expires in " + daysLeft() + "d";
        }
        return "until " + UIUtils.formatDateShort(validUntil);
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

    public String getContact() {
        return contact;
    }

    public void setContact(String contact) {
        this.contact = contact;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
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

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public void setValidUntil(LocalDate validUntil) {
        this.validUntil = validUntil;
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

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
    }

    public BigDecimal getDiscountPct() {
        return discountPct;
    }

    public void setDiscountPct(BigDecimal discountPct) {
        this.discountPct = discountPct;
    }

    public BigDecimal getTaxPct() {
        return taxPct;
    }

    public void setTaxPct(BigDecimal taxPct) {
        this.taxPct = taxPct;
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
}
