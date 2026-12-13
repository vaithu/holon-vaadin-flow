package com.holonplatform.vaadin.flow.demo.data.entity;

import com.holonplatform.core.beans.Identifier;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Read-only stock alert fixture persisted in the demo database and rendered by {@link ThresholdAlertListing}.
 */
@Entity(name = "crmstockalert")
@Table(name = "crm_stock_alert", indexes = @Index(name = "idx_crm_stock_alert_sku", columnList = "sku"))
public class StockAlert {

    public static final String OUT_OF_STOCK = "OUT_OF_STOCK";
    public static final String BELOW_REORDER = "BELOW_REORDER";
    public static final String OVERSTOCK = "OVERSTOCK";

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(name = "sku", nullable = false, length = 32)
    private String sku;

    @NotBlank
    @Column(name = "item_name", nullable = false, length = 120)
    private String name;

    @NotBlank
    @Column(name = "warehouse", nullable = false, length = 80)
    private String warehouse;

    @NotBlank
    @Column(name = "warehouse_code", nullable = false, length = 4)
    private String warehouseCode;

    @NotBlank
    @Column(name = "bay", nullable = false, length = 40)
    private String bay;

    @PositiveOrZero
    @Column(name = "on_hand", nullable = false)
    private int onHand;

    @Positive
    @Column(name = "reorder_point", nullable = false)
    private int reorderPoint;

    @Positive
    @Column(name = "scale_maximum", nullable = false)
    private int scaleMaximum;

    @NotNull
    @Column(name = "days_metric", nullable = false, precision = 8, scale = 2)
    private BigDecimal daysMetric;

    @NotNull
    @DecimalMin("0.00")
    @Column(name = "impact_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal impactAmount;

    @NotBlank
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @NotBlank
    @Column(name = "alert_state", nullable = false, length = 24)
    private String alertState;

    @NotBlank
    @Column(name = "action_label", nullable = false, length = 32)
    private String actionLabel;

    @Positive
    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    public ThresholdAlertListing.Row toAlertRow() {
        return new ThresholdAlertListing.Row(
                sku,
                name,
                warehouseCode,
                warehouse + " · " + bay,
                Integer.toString(onHand),
                "on hand",
                Math.min(100.0, Math.floor(onHand * 100.0 / reorderPoint)),
                Integer.toString(reorderPoint),
                OVERSTOCK.equals(alertState) ? "over" : "ROP",
                Math.min(100.0, reorderPoint * 100.0 / scaleMaximum),
                formattedDaysMetric(),
                metricCaption(),
                UIUtils.formatMoneyWhole(impactAmount, currency),
                OVERSTOCK.equals(alertState) ? "tied up" : "at avg cost",
                severity(),
                actionLabel,
                "View");
    }

    private ThresholdAlertListing.Severity severity() {
        return switch (alertState) {
            case OUT_OF_STOCK -> ThresholdAlertListing.Severity.CRITICAL;
            case BELOW_REORDER -> ThresholdAlertListing.Severity.WARNING;
            case OVERSTOCK -> ThresholdAlertListing.Severity.OVERSTOCK;
            default -> throw new IllegalStateException("Unsupported stock alert state: " + alertState);
        };
    }

    private String metricCaption() {
        return switch (alertState) {
            case OUT_OF_STOCK -> "stockout";
            case BELOW_REORDER -> "cover left";
            case OVERSTOCK -> "aged stock";
            default -> throw new IllegalStateException("Unsupported stock alert state: " + alertState);
        };
    }

    private String formattedDaysMetric() {
        BigDecimal value = daysMetric.stripTrailingZeros();
        if (value.scale() < 0) {
            value = value.setScale(0, RoundingMode.UNNECESSARY);
        }
        String number = value.abs().toPlainString();
        return value.signum() < 0 ? "−" + number + "d" : number + "d";
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getWarehouse() { return warehouse; }
    public void setWarehouse(String warehouse) { this.warehouse = warehouse; }
    public String getWarehouseCode() { return warehouseCode; }
    public void setWarehouseCode(String warehouseCode) { this.warehouseCode = warehouseCode; }
    public String getBay() { return bay; }
    public void setBay(String bay) { this.bay = bay; }
    public int getOnHand() { return onHand; }
    public void setOnHand(int onHand) { this.onHand = onHand; }
    public int getReorderPoint() { return reorderPoint; }
    public void setReorderPoint(int reorderPoint) { this.reorderPoint = reorderPoint; }
    public int getScaleMaximum() { return scaleMaximum; }
    public void setScaleMaximum(int scaleMaximum) { this.scaleMaximum = scaleMaximum; }
    public BigDecimal getDaysMetric() { return daysMetric; }
    public void setDaysMetric(BigDecimal daysMetric) { this.daysMetric = daysMetric; }
    public BigDecimal getImpactAmount() { return impactAmount; }
    public void setImpactAmount(BigDecimal impactAmount) { this.impactAmount = impactAmount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getAlertState() { return alertState; }
    public void setAlertState(String alertState) { this.alertState = alertState; }
    public String getActionLabel() { return actionLabel; }
    public void setActionLabel(String actionLabel) { this.actionLabel = actionLabel; }
    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
}
