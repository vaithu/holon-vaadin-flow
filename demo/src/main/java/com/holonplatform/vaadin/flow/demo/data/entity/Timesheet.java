package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.core.beans.Ignore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** One employee's hours for one week, the bean behind the Timesheets list, detail and new views. */
@Entity(name = "crmtimesheet")
@Table(name = "crm_timesheet", indexes = @Index(name = "idx_crm_timesheet_number", columnList = "number"))
public class Timesheet {

    public static final String STATUS_DRAFT = "Draft";
    public static final String STATUS_SUBMITTED = "Submitted";
    public static final String STATUS_APPROVED = "Approved";
    public static final String STATUS_REJECTED = "Rejected";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 20)
    @Column(name = "number", nullable = false, length = 20)
    private String number;

    @NotBlank(message = "Employee is required")
    @Size(max = 120)
    @Column(name = "employee_name", nullable = false, length = 120)
    private String employeeName;

    @NotNull(message = "Week starting is required")
    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @NotBlank
    @Size(max = 20)
    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "total_hours", nullable = false, precision = 6, scale = 2)
    private BigDecimal totalHours = BigDecimal.ZERO;

    @Size(max = 80)
    @Column(name = "approver", length = 80)
    private String approver;

    @Size(max = 400)
    @Column(name = "notes", length = 400)
    private String notes;

    @Column(name = "last_activity")
    private Instant lastActivity;

    /** The hours entered in the form by project key, seven values from the first day of the week. */
    @Ignore
    @Transient
    private Map<String, BigDecimal[]> hours;

    public boolean awaitsApproval() {
        return STATUS_SUBMITTED.equals(status);
    }

    /** The last day of the week. */
    public LocalDate weekEnd() {
        return weekStart.plusDays(6);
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

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName;
    }

    public LocalDate getWeekStart() {
        return weekStart;
    }

    public void setWeekStart(LocalDate weekStart) {
        this.weekStart = weekStart;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public BigDecimal getTotalHours() {
        return totalHours;
    }

    public void setTotalHours(BigDecimal totalHours) {
        this.totalHours = totalHours;
    }

    public String getApprover() {
        return approver;
    }

    public void setApprover(String approver) {
        this.approver = approver;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getLastActivity() {
        return lastActivity;
    }

    public void setLastActivity(Instant lastActivity) {
        this.lastActivity = lastActivity;
    }

    public Map<String, BigDecimal[]> getHours() {
        return hours;
    }

    public void setHours(Map<String, BigDecimal[]> hours) {
        this.hours = hours;
    }
}
