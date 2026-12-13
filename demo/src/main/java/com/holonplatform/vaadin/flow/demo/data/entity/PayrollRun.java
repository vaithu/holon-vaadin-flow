package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.holonplatform.core.beans.Identifier;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The pay for one week: the approved timesheets of that week priced into gross pay. */
@Entity(name = "crmpayrollrun")
@Table(name = "crm_payroll_run")
public class PayrollRun {

    public static final String STATUS_DRAFT = "Draft";
    public static final String STATUS_PAID = "Paid";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "number", nullable = false, length = 20)
    private String number;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "employees", nullable = false)
    private Integer employees;

    @Column(name = "total_hours", nullable = false, precision = 8, scale = 2)
    private BigDecimal totalHours;

    @Column(name = "gross_pay", nullable = false, precision = 14, scale = 2)
    private BigDecimal grossPay;

    @Column(name = "last_activity")
    private Instant lastActivity;

    /** The last day of the period. */
    public LocalDate periodEnd() {
        return periodStart.plusDays(6);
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

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public void setPeriodStart(LocalDate periodStart) {
        this.periodStart = periodStart;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getEmployees() {
        return employees;
    }

    public void setEmployees(Integer employees) {
        this.employees = employees;
    }

    public BigDecimal getTotalHours() {
        return totalHours;
    }

    public void setTotalHours(BigDecimal totalHours) {
        this.totalHours = totalHours;
    }

    public BigDecimal getGrossPay() {
        return grossPay;
    }

    public void setGrossPay(BigDecimal grossPay) {
        this.grossPay = grossPay;
    }

    public Instant getLastActivity() {
        return lastActivity;
    }

    public void setLastActivity(Instant lastActivity) {
        this.lastActivity = lastActivity;
    }
}
