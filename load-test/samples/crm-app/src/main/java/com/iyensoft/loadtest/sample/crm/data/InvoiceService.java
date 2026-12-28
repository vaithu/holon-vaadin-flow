package com.iyensoft.loadtest.sample.crm.data;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * Invoicing for the signed-in user's tenant. Creating an invoice decrements stock for every line, records the stock
 * movements and stores the invoice in one transaction; if any product lacks stock nothing is written.
 */
@Service
public class InvoiceService {

	public record Line(Product product, int quantity) {
	}

	/** Thrown inside the transaction so that it rolls back. */
	public static class InvoiceRejectedException extends RuntimeException {

		private static final long serialVersionUID = 1L;

		public InvoiceRejectedException(String message) {
			super(message);
		}
	}

	public static final String MOVEMENT_REASON = "Invoice";

	private final InvoiceRepository invoices;
	private final ProductRepository products;
	private final Timer createTimer;
	private final Timer listTimer;
	private final Counter created;
	private final Counter rejected;

	public InvoiceService(InvoiceRepository invoices, ProductRepository products, MeterRegistry registry) {
		this.invoices = invoices;
		this.products = products;
		this.createTimer = Timer.builder("crm.invoice.create").publishPercentileHistogram().register(registry);
		this.listTimer = Timer.builder("crm.invoice.list").publishPercentileHistogram().register(registry);
		this.created = Counter.builder("crm.invoices").tag("outcome", "created").register(registry);
		this.rejected = Counter.builder("crm.invoices").tag("outcome", "rejected").register(registry);
	}

	@Transactional(readOnly = true)
	public List<Invoice> recent(int offset, int limit) {
		return listTimer.record(() -> invoices.recent(CustomerService.tenant(), offset, limit));
	}

	@Transactional(readOnly = true)
	public int count() {
		return invoices.count(CustomerService.tenant());
	}

	/**
	 * @return the invoice number
	 * @throws InvoiceRejectedException when a product has too little stock or does not belong to the tenant; the
	 *                                  transaction is rolled back
	 */
	@Transactional
	public String create(Customer customer, List<Line> lines, String username, String sessionId) {
		if (lines.isEmpty()) {
			throw new IllegalArgumentException("an invoice needs at least one line");
		}
		int tenant = CustomerService.tenant();
		try {
			return createTimer.recordCallable(() -> {
				// Merge duplicate products and lock rows in id order so concurrent invoices cannot deadlock.
				Map<Long, Integer> quantities = new LinkedHashMap<>();
				lines.stream().sorted(Comparator.comparingLong(l -> l.product().id()))
						.forEach(l -> quantities.merge(l.product().id(), l.quantity(), Integer::sum));
				String number = invoices.nextNumber();
				String sessionHash = CustomerService.hash(sessionId);
				Map<Long, Integer> prices = new LinkedHashMap<>();
				long total = 0;
				for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
					if (e.getValue() <= 0) {
						throw new IllegalArgumentException("quantities must be positive");
					}
					Integer price = products.changeStock(tenant, e.getKey(), -e.getValue());
					if (price == null) {
						throw new InvoiceRejectedException("Insufficient stock for product " + e.getKey());
					}
					prices.put(e.getKey(), price);
					total += (long) price * e.getValue();
					products.insertMovement(tenant, e.getKey(), -e.getValue(), MOVEMENT_REASON, number, username,
							sessionHash);
				}
				long invoiceId = invoices.insert(tenant, number, customer.id(), total, username, sessionHash)
						.orElseThrow(() -> new InvoiceRejectedException("Unknown customer " + customer.id()));
				for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
					invoices.insertLine(invoiceId, e.getKey(), e.getValue(), prices.get(e.getKey()));
				}
				created.increment();
				return number;
			});
		} catch (InvoiceRejectedException e) {
			rejected.increment();
			throw e;
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}
}
