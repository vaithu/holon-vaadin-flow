package com.holonplatform.vaadin.flow.demo.data.entity;

import com.holonplatform.core.beans.Identifier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * CRM customer account, the bean behind the Customers list, detail and new views.
 */
@Entity(name = "crmcustomer")
@Table(name = "crm_customer", indexes = @Index(name = "idx_crm_customer_name", columnList = "name"))
public class Customer {

    public static final String STATUS_ACTIVE = "Active";
    public static final String STATUS_ONBOARDING = "Onboarding";
    public static final String STATUS_TRIAL = "Trial";
    public static final String STATUS_CHURN_RISK = "Churn-risk";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 20)
    @Column(name = "number", nullable = false, length = 20)
    private String number;

    @NotBlank
    @Size(max = 120)
    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Size(max = 160)
    @Column(name = "legal_name", length = 160)
    private String legalName;

    @Size(max = 40)
    @Column(name = "vat_id", length = 40)
    private String vatId;

    @Size(max = 80)
    @Column(name = "city", length = 80)
    private String city;

    @Size(max = 40)
    @Column(name = "region", length = 40)
    private String region;

    @Size(max = 20)
    @Column(name = "tier", length = 20)
    private String tier;

    @Size(max = 20)
    @Column(name = "status", length = 20)
    private String status;

    @Size(max = 80)
    @Column(name = "owner", length = 80)
    private String owner;

    @Size(max = 80)
    @Column(name = "industry", length = 80)
    private String industry;

    @Size(max = 40)
    @Column(name = "payment_terms", length = 40)
    private String paymentTerms;

    @Column(name = "open_ar", precision = 14, scale = 2)
    private BigDecimal openAr = BigDecimal.ZERO;

    @Column(name = "arr", precision = 14, scale = 2)
    private BigDecimal arr = BigDecimal.ZERO;

    @Column(name = "open_orders")
    private int openOrders;

    @Column(name = "contacts")
    private int contacts;

    @Column(name = "overdue_days")
    private int overdueDays;

    @Column(name = "vip")
    private boolean vip;

    @Column(name = "last_activity")
    private Instant lastActivity;

    public Customer() { /* JPA */ }

    public Long getId() { return id; }

    public void setId(Long id) { this.id = id; }

    public String getNumber() { return number; }

    public void setNumber(String number) { this.number = number; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getLegalName() { return legalName; }

    public void setLegalName(String legalName) { this.legalName = legalName; }

    public String getVatId() { return vatId; }

    public void setVatId(String vatId) { this.vatId = vatId; }

    public String getCity() { return city; }

    public void setCity(String city) { this.city = city; }

    public String getRegion() { return region; }

    public void setRegion(String region) { this.region = region; }

    public String getTier() { return tier; }

    public void setTier(String tier) { this.tier = tier; }

    public String getStatus() { return status; }

    public void setStatus(String status) { this.status = status; }

    public String getOwner() { return owner; }

    public void setOwner(String owner) { this.owner = owner; }

    public String getIndustry() { return industry; }

    public void setIndustry(String industry) { this.industry = industry; }

    public String getPaymentTerms() { return paymentTerms; }

    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }

    public BigDecimal getOpenAr() { return openAr; }

    public void setOpenAr(BigDecimal openAr) { this.openAr = openAr; }

    public BigDecimal getArr() { return arr; }

    public void setArr(BigDecimal arr) { this.arr = arr; }

    public int getOpenOrders() { return openOrders; }

    public void setOpenOrders(int openOrders) { this.openOrders = openOrders; }

    public int getContacts() { return contacts; }

    public void setContacts(int contacts) { this.contacts = contacts; }

    public int getOverdueDays() { return overdueDays; }

    public void setOverdueDays(int overdueDays) { this.overdueDays = overdueDays; }

    public boolean isVip() { return vip; }

    public void setVip(boolean vip) { this.vip = vip; }

    public Instant getLastActivity() { return lastActivity; }

    public void setLastActivity(Instant lastActivity) { this.lastActivity = lastActivity; }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Customer other && id != null && id.equals(other.id));
    }

    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : System.identityHashCode(this);
    }
}
