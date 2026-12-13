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
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity(name = "crmbalancesheetline")
@Table(name = "crm_balance_sheet_line", indexes = {
        @Index(name = "idx_crm_balance_sheet_group_position", columnList = "report_group, position")
})
public class BalanceSheetLine {

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Column(name = "position", nullable = false)
    private Integer position;

    @NotBlank
    @Size(max = 32)
    @Caption(value = "Report group", messageCode = "finance.balanceSheet.reportGroup")
    @Column(name = "report_group", nullable = false, length = 32)
    private String reportGroup;

    @NotBlank
    @Size(max = 16)
    @Caption(value = "Row type", messageCode = "finance.balanceSheet.rowType")
    @Column(name = "row_type", nullable = false, length = 16)
    private String rowType;

    @Size(max = 16)
    @Caption(value = "Code", messageCode = "finance.balanceSheet.code")
    @Column(name = "code", length = 16)
    private String code;

    @NotBlank
    @Size(max = 120)
    @Caption(value = "Account", messageCode = "finance.balanceSheet.account")
    @Column(name = "account", nullable = false, length = 120)
    private String account;

    @Size(max = 180)
    @Caption(value = "Formula", messageCode = "finance.balanceSheet.formula")
    @Column(name = "formula", length = 180)
    private String formula;

    @Size(max = 40)
    @Caption(value = "Jun 2026", messageCode = "finance.balanceSheet.currentValue")
    @Column(name = "current_value", length = 40)
    private String currentValue;

    @Size(max = 40)
    @Caption(value = "May 2026", messageCode = "finance.balanceSheet.priorValue")
    @Column(name = "prior_value", length = 40)
    private String priorValue;

    @Size(max = 40)
    @Caption(value = "Variance / benchmark", messageCode = "finance.balanceSheet.varianceOrBenchmark")
    @Column(name = "variance_or_benchmark", length = 40)
    private String varianceOrBenchmark;

    @Size(max = 32)
    @Caption(value = "Status", messageCode = "finance.balanceSheet.status")
    @Column(name = "status", length = 32)
    private String status;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }

    public String getReportGroup() {
        return reportGroup;
    }

    public void setReportGroup(String reportGroup) {
        this.reportGroup = reportGroup;
    }

    public String getRowType() {
        return rowType;
    }

    public void setRowType(String rowType) {
        this.rowType = rowType;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getAccount() {
        return account;
    }

    public void setAccount(String account) {
        this.account = account;
    }

    public String getFormula() {
        return formula;
    }

    public void setFormula(String formula) {
        this.formula = formula;
    }

    public String getCurrentValue() {
        return currentValue;
    }

    public void setCurrentValue(String currentValue) {
        this.currentValue = currentValue;
    }

    public String getPriorValue() {
        return priorValue;
    }

    public void setPriorValue(String priorValue) {
        this.priorValue = priorValue;
    }

    public String getVarianceOrBenchmark() {
        return varianceOrBenchmark;
    }

    public void setVarianceOrBenchmark(String varianceOrBenchmark) {
        this.varianceOrBenchmark = varianceOrBenchmark;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
