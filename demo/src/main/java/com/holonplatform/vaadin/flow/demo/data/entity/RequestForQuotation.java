package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.core.i18n.Caption;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request for quotation sent to a supplier, the bean behind the RFQ list, detail and form views.
 */
@Entity(name = "requestforquotation")
@Table(name = "crm_rfq")
public class RequestForQuotation {

    public static final String STATUS_DRAFT = "Draft";
    public static final String STATUS_SENT = "Sent";
    public static final String STATUS_QUOTE_RECEIVED = "Quote received";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "number", nullable = false, length = 20)
    private String number;

    @NotBlank(message = "Title is required")
    @Size(max = 160)
    @Column(name = "title", nullable = false, length = 160)
    private String title;

    @NotNull(message = "Response deadline is required")
    @Caption("Response deadline")
    @Column(name = "response_deadline", nullable = false)
    private LocalDate responseDeadline;

    @DecimalMin("0")
    @Column(name = "budget", precision = 14, scale = 2)
    private BigDecimal budget;

    @NotBlank
    @Size(max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "EUR";

    @NotBlank(message = "Supplier name is required")
    @Size(max = 120)
    @Caption("Supplier name")
    @Column(name = "supplier_name", nullable = false, length = 120)
    private String supplierName;

    @Size(max = 120)
    @Column(name = "contact", length = 120)
    private String contact;

    @Email
    @Size(max = 160)
    @Column(name = "email", length = 160)
    private String email;

    @Size(max = 20)
    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_DRAFT;

    @Size(max = 80)
    @Column(name = "owner", length = 80)
    private String owner;

    @Size(max = 500)
    @Column(name = "notes", length = 500)
    private String notes;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNumber() { return number; }
    public void setNumber(String number) { this.number = number; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDate getResponseDeadline() { return responseDeadline; }
    public void setResponseDeadline(LocalDate responseDeadline) { this.responseDeadline = responseDeadline; }
    public BigDecimal getBudget() { return budget; }
    public void setBudget(BigDecimal budget) { this.budget = budget; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
