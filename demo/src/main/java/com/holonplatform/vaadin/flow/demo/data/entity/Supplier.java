package com.holonplatform.vaadin.flow.demo.data.entity;

import java.time.Instant;
import java.util.Objects;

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

/** A company that supplies goods or services, the bean behind the Suppliers list, detail and new views. */
@Entity(name = "supplier")
@Table(name = "supplier", indexes = @Index(name = "idx_supplier_name", columnList = "name"))
public class Supplier {

    public static final String STATUS_ACTIVE = "Active";
    public static final String STATUS_PENDING = "Pending";
    public static final String STATUS_ON_HOLD = "On hold";
    public static final String STATUS_BLOCKED = "Blocked";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 20)
    @Column(name = "number", nullable = false, length = 20)
    private String number;

    @NotBlank(message = "Name is required")
    @Size(max = 120)
    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Size(max = 80)
    @Column(name = "category", length = 80)
    private String category;

    @Size(max = 80)
    @Column(name = "contact", length = 80)
    private String contact;

    @Size(max = 120)
    @Column(name = "email", length = 120)
    private String email;

    @NotBlank(message = "City is required")
    @Size(max = 80)
    @Column(name = "city", nullable = false, length = 80)
    private String city;

    @Size(max = 60)
    @Column(name = "country", length = 60)
    private String country;

    @Size(max = 40)
    @Column(name = "payment_terms", length = 40)
    private String paymentTerms;

    @NotBlank
    @Size(max = 20)
    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "last_activity")
    private Instant lastActivity;

    // Business rules. They are not named get/is, so bean introspection does not mistake them for properties.

    /** @return true while the supplier can receive orders */
    public boolean active() { return STATUS_ACTIVE.equals(status); }

    /** @return true while the supplier is paused */
    public boolean onHold() { return STATUS_ON_HOLD.equals(status); }

    /** @return true when new orders must not be placed with this supplier */
    public boolean blocked() { return STATUS_BLOCKED.equals(status); }

    /** @return true when the supplier needs attention before it is used again */
    public boolean needsAttention() { return STATUS_ON_HOLD.equals(status) || STATUS_BLOCKED.equals(status); }

    /** @return "City, Country", or just the city when the country is unknown */
    public String location() { return country == null || country.isBlank() ? city : city + ", " + country; }

    public Long getId() { return id; }

    public void setId(Long id) { this.id = id; }

    public String getNumber() { return number; }

    public void setNumber(String number) { this.number = number; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getCategory() { return category; }

    public void setCategory(String category) { this.category = category; }

    public String getContact() { return contact; }

    public void setContact(String contact) { this.contact = contact; }

    public String getEmail() { return email; }

    public void setEmail(String email) { this.email = email; }

    public String getCity() { return city; }

    public void setCity(String city) { this.city = city; }

    public String getCountry() { return country; }

    public void setCountry(String country) { this.country = country; }

    public String getPaymentTerms() { return paymentTerms; }

    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }

    public String getStatus() { return status; }

    public void setStatus(String status) { this.status = status; }

    public Instant getLastActivity() { return lastActivity; }

    public void setLastActivity(Instant lastActivity) { this.lastActivity = lastActivity; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Supplier other && id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
