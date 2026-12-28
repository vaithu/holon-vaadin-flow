package com.iyensoft.loadtest.sample.crm.data;

import java.util.List;
import java.util.Locale;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Products and stock movements. Every statement is scoped to a tenant. */
@Repository
public class ProductRepository {

	static final RowMapper<Product> PRODUCT = (rs, n) -> new Product(rs.getLong("id"), rs.getString("sku"),
			rs.getString("name"), rs.getInt("unit_price_cents"), rs.getInt("stock"), rs.getInt("version"));

	private final JdbcClient jdbc;

	public ProductRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<Product> find(int tenant, String text, int offset, int limit) {
		return jdbc.sql("""
				SELECT id, sku, name, unit_price_cents, stock, version FROM product
				WHERE tenant_id = :tenant
				  AND (CAST(:like AS text) IS NULL OR lower(name) LIKE :like OR lower(sku) LIKE :like)
				ORDER BY name, id
				OFFSET :offset LIMIT :limit
				""")
				.param("tenant", tenant)
				.param("like", like(text))
				.param("offset", offset)
				.param("limit", limit)
				.query(PRODUCT)
				.list();
	}

	public int count(int tenant, String text) {
		return jdbc.sql("""
				SELECT count(*) FROM product
				WHERE tenant_id = :tenant
				  AND (CAST(:like AS text) IS NULL OR lower(name) LIKE :like OR lower(sku) LIKE :like)
				""")
				.param("tenant", tenant)
				.param("like", like(text))
				.query(Integer.class)
				.single();
	}

	/**
	 * Changes the stock by {@code delta} unless that would make it negative.
	 *
	 * @return the product's unit price, or {@code null} if the product is not the tenant's or stock is insufficient
	 */
	public Integer changeStock(int tenant, long productId, int delta) {
		return jdbc.sql("""
				UPDATE product SET stock = stock + :delta, version = version + 1
				WHERE id = :id AND tenant_id = :tenant AND stock + :delta >= 0
				RETURNING unit_price_cents
				""")
				.param("delta", delta)
				.param("id", productId)
				.param("tenant", tenant)
				.query(Integer.class)
				.optional()
				.orElse(null);
	}

	public void insertMovement(int tenant, long productId, int quantity, String reason, String reference,
			String username, String sessionHash) {
		jdbc.sql("""
				INSERT INTO stock_movement (tenant_id, product_id, quantity, reason, reference, username, session_hash)
				VALUES (:tenant, :product, :quantity, :reason, :reference, :user, :session)
				""")
				.param("tenant", tenant)
				.param("product", productId)
				.param("quantity", quantity)
				.param("reason", reason)
				.param("reference", reference)
				.param("user", username)
				.param("session", sessionHash)
				.update();
	}

	/** Same escaping as {@link CustomerFilter#likePattern()}. */
	static String like(String text) {
		if (text == null || text.isBlank()) {
			return null;
		}
		return "%" + text.trim().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
				+ "%";
	}
}
