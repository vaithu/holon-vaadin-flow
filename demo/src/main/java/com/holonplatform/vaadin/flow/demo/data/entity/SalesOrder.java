package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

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

/** Sales order placed by a customer, the bean behind the Sales orders list, detail and new views. */
@Entity(name = "salesorder")
@Table(name = "sales_order", indexes = @Index(name = "idx_sales_order_number", columnList = "number"))
public class SalesOrder {

    public static final String STATUS_NEW = "New";
    public static final String STATUS_CONFIRMED = "Confirmed";
    public static final String STATUS_SHIPPED = "Shipped";
    public static final String STATUS_FULFILLED = "Fulfilled";
    public static final String STATUS_REJECTED = "Rejected";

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

    @Size(max = 80)
    @Column(name = "contact", length = 80)
    private String contact;

    @Size(max = 120)
    @Column(name = "email", length = 120)
    private String email;

    @Size(max = 40)
    @Column(name = "phone", length = 40)
    private String phone;

    @NotBlank
    @Size(max = 20)
    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "ordered_at", nullable = false)
    private Instant orderedAt;

    @NotBlank
    @Size(max = 3)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @NotNull(message = "Subtotal is required")
    @DecimalMin("0.00")
    @Column(name = "subtotal", nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal;

    @DecimalMin("0.00")
    @Column(name = "discount", precision = 14, scale = 2)
    private BigDecimal discount;

    @DecimalMin("0.00")
    @Column(name = "delivery", precision = 14, scale = 2)
    private BigDecimal delivery;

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

    /** The tax amount: the percentage applied to the subtotal less discount plus delivery. */
    public BigDecimal tax() {
        BigDecimal base = subtotal.subtract(zero(discount)).add(zero(delivery));
        return base.multiply(zero(taxPct).movePointLeft(2)).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal zero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNumber() { return number; }
    public void setNumber(String number) { this.number = number; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getOrderedAt() { return orderedAt; }
    public void setOrderedAt(Instant orderedAt) { this.orderedAt = orderedAt; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public BigDecimal getDiscount() { return discount; }
    public void setDiscount(BigDecimal discount) { this.discount = discount; }
    public BigDecimal getDelivery() { return delivery; }
    public void setDelivery(BigDecimal delivery) { this.delivery = delivery; }
    public BigDecimal getTaxPct() { return taxPct; }
    public void setTaxPct(BigDecimal taxPct) { this.taxPct = taxPct; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public Integer getItemCount() { return itemCount; }
    public void setItemCount(Integer itemCount) { this.itemCount = itemCount; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
