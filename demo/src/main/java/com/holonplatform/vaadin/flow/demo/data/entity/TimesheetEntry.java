package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.util.Arrays;

import com.holonplatform.core.beans.Identifier;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** The hours of one project in one {@link Timesheet}, a value for each day of the week, linked by the number. */
@Entity(name = "crmtimesheetentry")
@Table(name = "crm_timesheet_entry", indexes = @Index(name = "idx_crm_timesheet_entry_number", columnList = "timesheet_number"))
public class TimesheetEntry {

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "timesheet_number", nullable = false, length = 20)
    private String timesheetNumber;

    @Column(name = "position", nullable = false)
    private Integer position;

    @Column(name = "project_key", nullable = false, length = 20)
    private String projectKey;

    @Column(name = "d0", precision = 5, scale = 2)
    private BigDecimal d0;
    @Column(name = "d1", precision = 5, scale = 2)
    private BigDecimal d1;
    @Column(name = "d2", precision = 5, scale = 2)
    private BigDecimal d2;
    @Column(name = "d3", precision = 5, scale = 2)
    private BigDecimal d3;
    @Column(name = "d4", precision = 5, scale = 2)
    private BigDecimal d4;
    @Column(name = "d5", precision = 5, scale = 2)
    private BigDecimal d5;
    @Column(name = "d6", precision = 5, scale = 2)
    private BigDecimal d6;

    /** The seven days as an array, the first day of the week first. */
    public BigDecimal[] week() {
        return new BigDecimal[] { d0, d1, d2, d3, d4, d5, d6 };
    }

    /** Fills the seven days from an array, missing days stay empty. */
    public void fillWeek(BigDecimal[] week) {
        BigDecimal[] w = Arrays.copyOf(week, 7);
        d0 = w[0];
        d1 = w[1];
        d2 = w[2];
        d3 = w[3];
        d4 = w[4];
        d5 = w[5];
        d6 = w[6];
    }

    public BigDecimal getD0() { return d0; }
    public void setD0(BigDecimal v) { d0 = v; }
    public BigDecimal getD1() { return d1; }
    public void setD1(BigDecimal v) { d1 = v; }
    public BigDecimal getD2() { return d2; }
    public void setD2(BigDecimal v) { d2 = v; }
    public BigDecimal getD3() { return d3; }
    public void setD3(BigDecimal v) { d3 = v; }
    public BigDecimal getD4() { return d4; }
    public void setD4(BigDecimal v) { d4 = v; }
    public BigDecimal getD5() { return d5; }
    public void setD5(BigDecimal v) { d5 = v; }
    public BigDecimal getD6() { return d6; }
    public void setD6(BigDecimal v) { d6 = v; }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTimesheetNumber() {
        return timesheetNumber;
    }

    public void setTimesheetNumber(String timesheetNumber) {
        this.timesheetNumber = timesheetNumber;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }

    public String getProjectKey() {
        return projectKey;
    }

    public void setProjectKey(String projectKey) {
        this.projectKey = projectKey;
    }
}
