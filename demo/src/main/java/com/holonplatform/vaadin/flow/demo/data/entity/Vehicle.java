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
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Fleet vehicle: an entity with no status field and a form large enough to open on a page. */
@Entity(name = "crmvehicle")
@Table(name = "crm_vehicle")
public class Vehicle {

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Plate is required")
    @Size(max = 12)
    @Column(name = "plate", nullable = false, length = 12)
    private String plate;

    @NotBlank(message = "Make is required")
    @Size(max = 60)
    @Column(name = "make", nullable = false, length = 60)
    private String make;

    @NotBlank(message = "Model is required")
    @Size(max = 60)
    @Column(name = "model", nullable = false, length = 60)
    private String model;

    @NotNull
    @Min(1990)
    @Max(2100)
    @Column(name = "model_year", nullable = false)
    private Integer modelYear;

    @NotBlank
    @Caption("Fuel type")
    @Column(name = "fuel_type", nullable = false, length = 20)
    private String fuelType = "Diesel";

    @Min(0)
    @Column(name = "mileage")
    private Integer mileage;

    @Caption("Assigned to")
    @Size(max = 120)
    @Column(name = "assigned_to", length = 120)
    private String assignedTo;

    @Size(max = 120)
    @Column(name = "location", length = 120)
    private String location;

    @Caption("Purchase date")
    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Caption("Purchase price")
    @DecimalMin("0")
    @Column(name = "purchase_price", precision = 12, scale = 2)
    private BigDecimal purchasePrice;

    @Size(max = 500)
    @Column(name = "notes", length = 500)
    private String notes;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPlate() { return plate; }
    public void setPlate(String plate) { this.plate = plate; }
    public String getMake() { return make; }
    public void setMake(String make) { this.make = make; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public Integer getModelYear() { return modelYear; }
    public void setModelYear(Integer modelYear) { this.modelYear = modelYear; }
    public String getFuelType() { return fuelType; }
    public void setFuelType(String fuelType) { this.fuelType = fuelType; }
    public Integer getMileage() { return mileage; }
    public void setMileage(Integer mileage) { this.mileage = mileage; }
    public String getAssignedTo() { return assignedTo; }
    public void setAssignedTo(String assignedTo) { this.assignedTo = assignedTo; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) { this.purchasePrice = purchasePrice; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String title() {
        return make + " " + model;
    }
}
