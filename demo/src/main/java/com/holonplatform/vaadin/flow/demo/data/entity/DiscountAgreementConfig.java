package com.holonplatform.vaadin.flow.demo.data.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.holonplatform.core.beans.Identifier;
import com.iyensoft.vaadin.flow.lines.DiscountAgreement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A discount agreed with a customer, per line (optionally for one item or item group) or on the whole document.
 */
@Entity(name = "discountagreement")
@Table(name = "discount_agreement")
public class DiscountAgreementConfig {

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer", nullable = false, length = 120)
    private String customer;

    /** {@code LINE} or {@code DOCUMENT}. */
    @Column(name = "scope", nullable = false, length = 10)
    private String scope;

    @Column(name = "item", length = 80)
    private String item;

    @Column(name = "item_group", length = 40)
    private String itemGroup;

    @Column(name = "percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal percent;

    @Column(name = "valid_from")
    private LocalDate validFrom;

    @Column(name = "valid_to")
    private LocalDate validTo;

    /** @return the engine's view of this row */
    public DiscountAgreement toAgreement() {
        return new DiscountAgreement(customer, DiscountAgreement.Scope.valueOf(scope), item, itemGroup, percent,
                validFrom, validTo);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCustomer() {
        return customer;
    }

    public void setCustomer(String customer) {
        this.customer = customer;
    }

    public String getScope() {
        return scope;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }

    public String getItem() {
        return item;
    }

    public void setItem(String item) {
        this.item = item;
    }

    public String getItemGroup() {
        return itemGroup;
    }

    public void setItemGroup(String itemGroup) {
        this.itemGroup = itemGroup;
    }

    public BigDecimal getPercent() {
        return percent;
    }

    public void setPercent(BigDecimal percent) {
        this.percent = percent;
    }

    public LocalDate getValidFrom() {
        return validFrom;
    }

    public void setValidFrom(LocalDate validFrom) {
        this.validFrom = validFrom;
    }

    public LocalDate getValidTo() {
        return validTo;
    }

    public void setValidTo(LocalDate validTo) {
        this.validTo = validTo;
    }
}
