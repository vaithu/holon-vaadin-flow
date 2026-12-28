package com.holonplatform.vaadin.flow.demo.data.entity;

import java.time.LocalDate;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.core.i18n.Caption;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A person who drives company vehicles. Nine inputs, so its form opens in a sheet (fewer than ten). */
@Entity(name = "driver")
@Table(name = "crm_driver")
public class Driver {

    public static final String STATUS_ACTIVE = "Active";
    public static final String STATUS_ON_LEAVE = "On leave";
    public static final String STATUS_SUSPENDED = "Suspended";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Caption("Name")
    @NotBlank(message = "Name is required")
    @Size(max = 120)
    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @NotBlank(message = "Licence number is required")
    @Caption("Licence number")
    @Size(max = 30)
    @Column(name = "licence_number", nullable = false, length = 30)
    private String licenceNumber;

    @NotBlank
    @Caption("Licence class")
    @Column(name = "licence_class", nullable = false, length = 10)
    private String licenceClass = "B";

    @NotBlank
    @Caption("Status")
    @Column(name = "status", nullable = false, length = 20)
    private String status = STATUS_ACTIVE;

    @Size(max = 40)
    @Column(name = "phone", length = 40)
    private String phone;

    @Email
    @Size(max = 120)
    @Column(name = "email", length = 120)
    private String email;

    @NotNull
    @Caption("Licence expires")
    @Column(name = "licence_expiry", nullable = false)
    private LocalDate licenceExpiry;

    @Caption("Hired")
    @Column(name = "hire_date")
    private LocalDate hireDate;

    @Size(max = 500)
    @Column(name = "notes", length = 500)
    private String notes;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLicenceNumber() { return licenceNumber; }
    public void setLicenceNumber(String licenceNumber) { this.licenceNumber = licenceNumber; }
    public String getLicenceClass() { return licenceClass; }
    public void setLicenceClass(String licenceClass) { this.licenceClass = licenceClass; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public LocalDate getLicenceExpiry() { return licenceExpiry; }
    public void setLicenceExpiry(LocalDate licenceExpiry) { this.licenceExpiry = licenceExpiry; }
    public LocalDate getHireDate() { return hireDate; }
    public void setHireDate(LocalDate hireDate) { this.hireDate = hireDate; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
