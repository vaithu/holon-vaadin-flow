package com.iyensoft.loadtest.sample.crm.data;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/** Stock levels of the signed-in user's tenant; every adjustment is recorded as a stock movement. */
@Service
public class InventoryService {

	public enum AdjustOutcome {
		ADJUSTED, INSUFFICIENT_STOCK
	}

	public static final List<String> REASONS = List.of("Received", "Returned", "Damaged", "Count correction");

	private final ProductRepository products;
	private final Timer searchTimer;
	private final Timer adjustTimer;
	private final Counter adjusted;
	private final Counter rejected;

	public InventoryService(ProductRepository products, MeterRegistry registry) {
		this.products = products;
		this.searchTimer = Timer.builder("crm.inventory.search").publishPercentileHistogram().register(registry);
		this.adjustTimer = Timer.builder("crm.inventory.adjust").publishPercentileHistogram().register(registry);
		this.adjusted = Counter.builder("crm.inventory.adjustments").tag("outcome", "adjusted").register(registry);
		this.rejected = Counter.builder("crm.inventory.adjustments").tag("outcome", "insufficient_stock")
				.register(registry);
	}

	@Transactional(readOnly = true)
	public List<Product> find(String text, int offset, int limit) {
		return searchTimer.record(() -> products.find(CustomerService.tenant(), text, offset, limit));
	}

	@Transactional(readOnly = true)
	public int count(String text) {
		return products.count(CustomerService.tenant(), text);
	}

	/** Adds {@code quantity} (negative to remove) and records the movement in the same transaction. */
	@Transactional
	public AdjustOutcome adjust(Product product, int quantity, String reason, String username, String sessionId) {
		if (quantity == 0) {
			throw new IllegalArgumentException("quantity must not be 0");
		}
		if (!REASONS.contains(reason)) {
			throw new IllegalArgumentException("unknown reason " + reason);
		}
		int tenant = CustomerService.tenant();
		return adjustTimer.record(() -> {
			if (products.changeStock(tenant, product.id(), quantity) == null) {
				rejected.increment();
				return AdjustOutcome.INSUFFICIENT_STOCK;
			}
			products.insertMovement(tenant, product.id(), quantity, reason, null, username,
					CustomerService.hash(sessionId));
			adjusted.increment();
			return AdjustOutcome.ADJUSTED;
		});
	}
}
