package com.iyensoft.loadtest.sample.crm.data;

public record Product(long id, String sku, String name, int unitPriceCents, int stock, int version) {

	public String label() {
		return name + " (" + sku + ")";
	}
}
