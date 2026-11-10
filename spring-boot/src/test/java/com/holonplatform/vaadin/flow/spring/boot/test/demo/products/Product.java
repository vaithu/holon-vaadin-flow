package com.holonplatform.vaadin.flow.spring.boot.test.demo.products;

import com.holonplatform.core.i18n.Caption;
import com.iyensoft.vaadin.flow.components.StatusBadge;

/**
 * Product bean of the Acme CRM catalogue.
 */
public class Product {

	private String id;
	@Caption("SKU")
	private String sku;
	@Caption("Product name")
	private String name;
	private String category;
	private String supplier;
	private String warehouse;
	@Caption("EAN")
	private String ean;
	private String unit;
	private Double price;
	private int stock;
	@Caption("Reorder level")
	private int reorderLevel;
	private String status;
	private String description;

	public Product() {
	}

	public Product(String id, String name, String category, String supplier, String warehouse, double price, int stock,
			int reorderLevel, String status) {
		this.id = id;
		this.sku = "PRD-" + id;
		this.name = name;
		this.category = category;
		this.supplier = supplier;
		this.warehouse = warehouse;
		this.price = price;
		this.stock = stock;
		this.reorderLevel = reorderLevel;
		this.status = status;
		this.unit = "pcs";
		this.ean = "4006381" + id + "52";
	}

	public String getPriceText() {
		return price == null ? "—" : String.format("€%,.2f", price);
	}

	/** Stock value at list price; 0 while the price is not set. */
	public double getStockValueAmount() {
		return price == null ? 0 : price * stock;
	}

	public String getStockValue() {
		return String.format("€%,.0f", getStockValueAmount());
	}

	public StatusBadge.Variant getStatusVariant() {
		return switch (status == null ? "" : status) {
		case "Active" -> StatusBadge.Variant.SUCCESS;
		case "Low stock" -> StatusBadge.Variant.WARNING;
		case "Discontinued" -> StatusBadge.Variant.DANGER;
		default -> StatusBadge.Variant.INFO;
		};
	}

	public String getId() { return id; }
	public void setId(String id) { this.id = id; }
	public String getSku() { return sku; }
	public void setSku(String sku) { this.sku = sku; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getCategory() { return category; }
	public void setCategory(String category) { this.category = category; }
	public String getSupplier() { return supplier; }
	public void setSupplier(String supplier) { this.supplier = supplier; }
	public String getWarehouse() { return warehouse; }
	public void setWarehouse(String warehouse) { this.warehouse = warehouse; }
	public String getEan() { return ean; }
	public void setEan(String ean) { this.ean = ean; }
	public String getUnit() { return unit; }
	public void setUnit(String unit) { this.unit = unit; }
	public Double getPrice() { return price; }
	public void setPrice(Double price) { this.price = price; }
	public int getStock() { return stock; }
	public void setStock(int stock) { this.stock = stock; }
	public int getReorderLevel() { return reorderLevel; }
	public void setReorderLevel(int reorderLevel) { this.reorderLevel = reorderLevel; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getDescription() { return description; }
	public void setDescription(String description) { this.description = description; }
}
