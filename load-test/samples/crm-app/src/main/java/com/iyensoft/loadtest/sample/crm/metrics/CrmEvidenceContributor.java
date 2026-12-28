package com.iyensoft.loadtest.sample.crm.metrics;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.iyensoft.loadtest.instrumentation.evidence.EvidenceContributor;

/**
 * Application-specific section ({@code crm}) of {@code /actuator/loadtestevidence}: proves from the
 * server's point of view that load-test traffic executed real business logic in independent sessions.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CrmEvidenceContributor implements EvidenceContributor {

	private final JdbcClient jdbc;

	public CrmEvidenceContributor(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public String name() {
		return "crm";
	}

	@Override
	public Object evidence() {
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("audit", jdbc.sql("""
				SELECT count(*)                     AS saves,
				       count(DISTINCT session_hash) AS distinct_sessions,
				       count(DISTINCT username)     AS distinct_users,
				       count(DISTINCT customer_id)  AS distinct_customers,
				       min(saved_at)                AS first_save,
				       max(saved_at)                AS last_save
				FROM customer_audit
				""").query().singleRow());
		result.put("customersModified",
				jdbc.sql("SELECT count(*) FROM customer WHERE version > 0").query(Long.class).single());
		result.put("inventory", jdbc.sql("""
				SELECT count(*) FILTER (WHERE reason <> 'Invoice')                AS adjustments,
				       count(*) FILTER (WHERE reason = 'Invoice')                 AS invoice_movements,
				       count(DISTINCT session_hash)                               AS distinct_sessions,
				       count(DISTINCT username)                                   AS distinct_users,
				       count(DISTINCT product_id)                                 AS distinct_products
				FROM stock_movement
				""").query().singleRow());
		result.put("invoices", jdbc.sql("""
				SELECT count(*)                     AS created,
				       (SELECT count(*) FROM invoice_line) AS lines,
				       count(DISTINCT session_hash) AS distinct_sessions,
				       count(DISTINCT username)     AS distinct_users,
				       coalesce(sum(total_cents), 0) AS total_cents
				FROM invoice
				""").query().singleRow());
		// Consistency checks under concurrency, as violation counts that must stay 0. The load-test report raises a
		// critical finding for any section's 'invariants' entry above 0.
		Map<String, Object> invariants = new LinkedHashMap<>();
		// Stock must equal the seeded stock plus every recorded movement; any difference is a lost update.
		invariants.put("stockMismatches", jdbc.sql("""
				SELECT count(*) FROM product p
				WHERE p.stock <> p.initial_stock
				      + coalesce((SELECT sum(m.quantity) FROM stock_movement m WHERE m.product_id = p.id), 0)
				""").query(Long.class).single());
		invariants.put("invoiceTotalMismatches", jdbc.sql("""
				SELECT count(*) FROM invoice i
				WHERE i.total_cents <> coalesce((SELECT sum(l.quantity::bigint * l.unit_price_cents)
				                                 FROM invoice_line l WHERE l.invoice_id = i.id), 0)
				""").query(Long.class).single());
		invariants.put("crossTenantViolations", jdbc.sql("""
				SELECT (SELECT count(*) FROM customer_audit a JOIN customer c ON c.id = a.customer_id
				        WHERE a.tenant_id IS DISTINCT FROM c.tenant_id)
				     + (SELECT count(*) FROM stock_movement m JOIN product p ON p.id = m.product_id
				        WHERE m.tenant_id <> p.tenant_id)
				     + (SELECT count(*) FROM invoice i JOIN customer c ON c.id = i.customer_id
				        WHERE i.tenant_id <> c.tenant_id)
				     + (SELECT count(*) FROM invoice_line l JOIN invoice i ON i.id = l.invoice_id
				        JOIN product p ON p.id = l.product_id WHERE i.tenant_id <> p.tenant_id)
				""").query(Long.class).single());
		result.put("invariants", invariants);
		result.put("tenants", jdbc.sql("""
				SELECT t.tenant_key AS tenant,
				       (SELECT count(*) FROM customer_audit a WHERE a.tenant_id = t.id)   AS customer_saves,
				       (SELECT count(*) FROM stock_movement m WHERE m.tenant_id = t.id
				                                                AND m.reason <> 'Invoice') AS stock_adjustments,
				       (SELECT count(*) FROM invoice i WHERE i.tenant_id = t.id)          AS invoices
				FROM tenant t ORDER BY t.id
				""").query().listOfRows());
		return result;
	}
}
