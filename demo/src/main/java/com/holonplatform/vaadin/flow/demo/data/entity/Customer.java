package com.holonplatform.vaadin.flow.demo.data.entity;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.core.i18n.Caption;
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
@Entity(name = "customer")
@Table(name = "crm_customer", indexes = {
        // the default order and the position lookup compare (name, id), so one index serves both
        @Index(name = "idx_crm_customer_name_id", columnList = "name, id"),
        @Index(name = "idx_crm_customer_created_id", columnList = "created_at, id"),
        @Index(name = "idx_crm_customer_status_name", columnList = "status, name") })
public class Customer {

    public static final String STATUS_ACTIVE = "Active";
    public static final String STATUS_ONBOARDING = "Onboarding";
    public static final String STATUS_TRIAL = "Trial";
    public static final String STATUS_CHURN_RISK = "Churn-risk";

    public static final String TIER_STRATEGIC = "T1";
    public static final String TIER_GROWTH = "T2";
    public static final String TIER_STANDARD = "T3";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 20)
    @Column(name = "number", nullable = false, length = 20)
    private String number;

    @NotBlank(message = "Account name is required")
    @Size(max = 120)
    @Caption("Customer")
    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Size(max = 160)
    @Column(name = "legal_name", length = 160)
    private String legalName;

    @Size(max = 40)
    @Column(name = "vat_id", length = 40)
    private String vatId;

    @NotBlank(message = "City is required")
    @Size(max = 80)
    @Column(name = "city", length = 80)
    private String city;

    @Size(max = 40)
    @Caption("Region")
    @Column(name = "region", length = 40)
    private String region;

    @NotBlank(message = "Tier is required")
    @Size(max = 20)
    @Caption("Tier")
    @Column(name = "tier", length = 20)
    private String tier;

    @NotBlank(message = "Status is required")
    @Size(max = 20)
    @Caption("Status")
    @Column(name = "status", length = 20)
    private String status;

    @Size(max = 80)
    @Caption("Owner")
    @Column(name = "owner", length = 80)
    private String owner;

    @Size(max = 80)
    @Column(name = "industry", length = 80)
    private String industry;

    @Size(max = 40)
    @Column(name = "payment_terms", length = 40)
    private String paymentTerms;

    @Caption("Open AR")
    @Column(name = "open_ar", precision = 14, scale = 2)
    private BigDecimal openAr = BigDecimal.ZERO;

    @Caption("ARR")
    @Column(name = "arr", precision = 14, scale = 2)
    private BigDecimal arr = BigDecimal.ZERO;

    @Caption("Open SOs")
    @Column(name = "open_orders")
    private int openOrders;

    @Column(name = "contacts")
    private int contacts;

    @Column(name = "overdue_days")
    private int overdueDays;

    @Column(name = "vip")
    private boolean vip;

    @Caption("Last activity")
    @Column(name = "last_activity")
    private Instant lastActivity;

    @Caption("Created")
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public Customer() { /* JPA */ }

    @jakarta.persistence.PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Instant getCreatedAt() { return createdAt; }

    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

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

    // Business rules. They are not named get/is, so bean introspection does not mistake them for properties.

    /** @return true for a tier 1 (strategic) account */
    public boolean strategic() { return TIER_STRATEGIC.equals(tier); }

    /** @return true when the customer has an overdue balance */
    public boolean overdue() { return overdueDays > 0; }

    /** @return true when nothing is owed */
    public boolean settled() { return openArOrZero().signum() == 0; }

    /** @return the open receivables, zero when unknown */
    public BigDecimal openArOrZero() { return openAr == null ? BigDecimal.ZERO : openAr; }

    /** @return the annual recurring revenue, zero when unknown */
    public BigDecimal arrOrZero() { return arr == null ? BigDecimal.ZERO : arr; }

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
