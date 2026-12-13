package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;

import com.holonplatform.core.beans.Identifier;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * One stored line of a quotation or a sales invoice. The values every document has are columns, so they can be
 * queried and summed; the values only some countries or document types have (HSN code, unit, PO line reference, …)
 * are kept in {@link #getAttributes() attributes}, so a new configured column needs no schema change.
 */
@Entity(name = "documentline")
@Table(name = "document_line", indexes = @Index(name = "idx_document_line_doc", columnList = "document_type,document_number"))
public class DocumentLine {

    public static final String QUOTATION = "QUOTATION";
    public static final String INVOICE = "INVOICE";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_type", nullable = false, length = 20)
    private String documentType;

    @Column(name = "document_number", nullable = false, length = 20)
    private String documentNumber;

    @Column(name = "position", nullable = false)
    private Integer position;

    @Column(name = "item", nullable = false, length = 80)
    private String item;

    @Column(name = "quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(name = "rate", nullable = false, precision = 14, scale = 2)
    private BigDecimal rate;

    @Column(name = "discount_pct", precision = 5, scale = 2)
    private BigDecimal discountPct;

    @Column(name = "tax_rate", precision = 5, scale = 2)
    private BigDecimal taxRate;

    /** After the line discount and this line's share of the document discount: the tax base. */
    @Column(name = "taxable", precision = 14, scale = 2)
    private BigDecimal taxable;

    @Column(name = "tax", precision = 14, scale = 2)
    private BigDecimal tax;

    @Column(name = "total", precision = 14, scale = 2)
    private BigDecimal total;

    /** The other values, one {@code key=value} per line. */
    @Column(name = "attributes", length = 2000)
    private String attributes;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getDocumentType() {
        return documentType;
    }

    public void setDocumentType(String documentType) {
        this.documentType = documentType;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }

    public String getItem() {
        return item;
    }

    public void setItem(String item) {
        this.item = item;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public void setRate(BigDecimal rate) {
        this.rate = rate;
    }

    public BigDecimal getDiscountPct() {
        return discountPct;
    }

    public void setDiscountPct(BigDecimal discountPct) {
        this.discountPct = discountPct;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        this.taxRate = taxRate;
    }

    public BigDecimal getTaxable() {
        return taxable;
    }

    public void setTaxable(BigDecimal taxable) {
        this.taxable = taxable;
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

    public String getAttributes() {
        return attributes;
    }

    public void setAttributes(String attributes) {
        this.attributes = attributes;
    }
}
