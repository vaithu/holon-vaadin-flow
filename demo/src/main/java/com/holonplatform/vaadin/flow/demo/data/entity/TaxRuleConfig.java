package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;

import com.holonplatform.core.beans.Identifier;
import com.iyensoft.vaadin.flow.lines.LineContext;
import com.iyensoft.vaadin.flow.lines.TaxComponent;
import com.iyensoft.vaadin.flow.lines.TaxRule;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One configured tax rule: in the matching contexts, charge the component at a share of the line's tax rate. Indian
 * intra-state GST is two rows (CGST and SGST at 0.5), inter-state one (IGST at 1).
 */
@Entity(name = "taxrule")
@Table(name = "tax_rule")
public class TaxRuleConfig {

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, length = 20)
    private String code;

    @Column(name = "label", nullable = false, length = 40)
    private String label;

    @Column(name = "share", nullable = false, precision = 6, scale = 4)
    private BigDecimal share;

    @Column(name = "conditions", length = 200)
    private String conditions;

    @Column(name = "position", nullable = false)
    private Integer position;

    /** @return the engine's view of this row */
    public TaxRule toRule() {
        return new TaxRule(new TaxComponent(code, label), share, LineContext.conditions(conditions));
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public BigDecimal getShare() {
        return share;
    }

    public void setShare(BigDecimal share) {
        this.share = share;
    }

    public String getConditions() {
        return conditions;
    }

    public void setConditions(String conditions) {
        this.conditions = conditions;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }
}
