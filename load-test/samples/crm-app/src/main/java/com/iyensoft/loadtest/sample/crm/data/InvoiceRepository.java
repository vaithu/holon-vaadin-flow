package com.iyensoft.loadtest.sample.crm.data;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Invoices and their lines. Every statement is scoped to a tenant. */
@Repository
public class InvoiceRepository {

	private final JdbcClient jdbc;

	public InvoiceRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<Invoice> recent(int tenant, int offset, int limit) {
		return jdbc.sql("""
				SELECT i.id, i.number, c.name AS customer, i.total_cents, i.username, i.created_at,
				       (SELECT count(*) FROM invoice_line l WHERE l.invoice_id = i.id) AS lines
				FROM invoice i JOIN customer c ON c.id = i.customer_id
				WHERE i.tenant_id = :tenant
				ORDER BY i.id DESC
				OFFSET :offset LIMIT :limit
				""")
				.param("tenant", tenant)
				.param("offset", offset)
				.param("limit", limit)
				.query((rs, n) -> new Invoice(rs.getLong("id"), rs.getString("number"), rs.getString("customer"),
						rs.getLong("total_cents"), rs.getInt("lines"), rs.getString("username"),
						toInstant(rs.getTimestamp("created_at"))))
				.list();
	}

	public int count(int tenant) {
		return jdbc.sql("SELECT count(*) FROM invoice WHERE tenant_id = :tenant").param("tenant", tenant)
				.query(Integer.class).single();
	}

	public String nextNumber() {
		return "INV-%07d".formatted(jdbc.sql("SELECT nextval('invoice_number_seq')").query(Long.class).single());
	}

	/** @return the new invoice id, or empty when the customer is not the tenant's */
	public Optional<Long> insert(int tenant, String number, long customerId, long totalCents, String username,
			String sessionHash) {
		return jdbc.sql("""
				INSERT INTO invoice (tenant_id, number, customer_id, total_cents, username, session_hash)
				SELECT :tenant, :number, c.id, :total, :user, :session FROM customer c
				WHERE c.id = :customer AND c.tenant_id = :tenant
				RETURNING id
				""")
				.param("tenant", tenant)
				.param("number", number)
				.param("customer", customerId)
				.param("total", totalCents)
				.param("user", username)
				.param("session", sessionHash)
				.query(Long.class)
				.optional();
	}

	public void insertLine(long invoiceId, long productId, int quantity, int unitPriceCents) {
		jdbc.sql("""
				INSERT INTO invoice_line (invoice_id, product_id, quantity, unit_price_cents)
				VALUES (:invoice, :product, :quantity, :price)
				""")
				.param("invoice", invoiceId)
				.param("product", productId)
				.param("quantity", quantity)
				.param("price", unitPriceCents)
				.update();
	}

	private static java.time.Instant toInstant(Timestamp ts) {
		return ts == null ? null : ts.toInstant();
	}
}
