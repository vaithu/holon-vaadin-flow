package com.holonplatform.vaadin.flow.demo.data.entity;

import com.holonplatform.core.i18n.Caption;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Plain (non-persisted) demo bean for {@code InvoiceAIFormFillDemoView} — a draft invoice form the
 * AI assistant pre-fills from an uploaded PDF or pasted text, for the user to review and confirm
 * before any save action. Deliberately not a JPA entity: this demo is only about the AI-driven
 * extraction-and-fill flow, not persistence.
 */
public class InvoiceDraft {

    @Caption("Supplier Name")
    private String supplierName;

    @Caption("Invoice Number")
    private String invoiceNumber;

    @Caption("Amount")
    private BigDecimal amount;

    @Caption("Due Date")
    private LocalDate dueDate;

    public InvoiceDraft() { /* for BeanPropertyInputForm / BeanPropertySet */ }

    public String getSupplierName()                   { return supplierName; }
    public void setSupplierName(String supplierName)   { this.supplierName = supplierName; }

    public String getInvoiceNumber()                   { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber)  { this.invoiceNumber = invoiceNumber; }

    public BigDecimal getAmount()                       { return amount; }
    public void setAmount(BigDecimal amount)            { this.amount = amount; }

    public LocalDate getDueDate()                       { return dueDate; }
    public void setDueDate(LocalDate dueDate)           { this.dueDate = dueDate; }
}
