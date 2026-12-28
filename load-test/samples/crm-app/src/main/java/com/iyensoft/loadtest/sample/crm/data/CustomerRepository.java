package com.iyensoft.loadtest.sample.crm.data;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CustomerRepository {

	/** Whitelist: grid sort properties are user-controlled, so never interpolate them directly. */
	private static final Map<String, String> SORT_COLUMNS = Map.of("name", "name", "email", "email", "city",
			"city", "status", "status", "creditLimit", "credit_limit");

	private final JdbcClient jdbc;

	public CustomerRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public List<Customer> find(int tenant, CustomerFilter filter, int offset, int limit, String sortProperty,
			boolean ascending) {
		String column = SORT_COLUMNS.getOrDefault(sortProperty, "name");
		String sql = """
				SELECT id, name, email, city, status, credit_limit, version, updated_at
				FROM customer
				WHERE tenant_id = :tenant
				  AND (CAST(:like AS text) IS NULL OR lower(name) LIKE :like OR lower(email) LIKE :like)
				  AND (CAST(:status AS text) IS NULL OR status = :status)
				ORDER BY %s %s, id
				OFFSET :offset LIMIT :limit
				""".formatted(column, ascending ? "ASC" : "DESC");
		return jdbc.sql(sql)
				.param("tenant", tenant)
				.param("like", filter.likePattern())
				.param("status", filter.status())
				.param("offset", offset)
				.param("limit", limit)
				.query((rs, n) -> new Customer(rs.getLong("id"), rs.getString("name"), rs.getString("email"),
						rs.getString("city"), rs.getString("status"), rs.getInt("credit_limit"), rs.getInt("version"),
						toInstant(rs.getTimestamp("updated_at"))))
				.list();
	}

	public int count(int tenant, CustomerFilter filter) {
		return jdbc.sql("""
				SELECT count(*) FROM customer
				WHERE tenant_id = :tenant
				  AND (CAST(:like AS text) IS NULL OR lower(name) LIKE :like OR lower(email) LIKE :like)
				  AND (CAST(:status AS text) IS NULL OR status = :status)
				""")
				.param("tenant", tenant)
				.param("like", filter.likePattern())
				.param("status", filter.status())
				.query(Integer.class)
				.single();
	}

	/** @return {@code true} if the row was updated, {@code false} on an optimistic-lock conflict */
	public boolean update(int tenant, long id, int expectedVersion, String name, String email, String status,
			int creditLimit, String updatedBy) {
		return jdbc.sql("""
				UPDATE customer
				SET name = :name, email = :email, status = :status, credit_limit = :credit,
				    version = version + 1, updated_at = now(), updated_by = :by
				WHERE id = :id AND version = :version AND tenant_id = :tenant
				""")
				.param("name", name)
				.param("email", email)
				.param("status", status)
				.param("credit", creditLimit)
				.param("by", updatedBy)
				.param("id", id)
				.param("version", expectedVersion)
				.param("tenant", tenant)
				.update() == 1;
	}

	public void insertAudit(int tenant, long customerId, String username, String sessionHash, int oldCredit, int newCredit) {
		jdbc.sql("""
				INSERT INTO customer_audit (tenant_id, customer_id, username, session_hash, old_credit_limit, new_credit_limit)
				VALUES (:tenant, :customer, :user, :session, :old, :new)
				""")
				.param("tenant", tenant)
				.param("customer", customerId)
				.param("user", username)
				.param("session", sessionHash)
				.param("old", oldCredit)
				.param("new", newCredit)
				.update();
	}

	public Optional<Customer> findById(int tenant, long id) {
		return jdbc.sql("SELECT id, name, email, city, status, credit_limit, version, updated_at FROM customer WHERE id = :id AND tenant_id = :tenant")
				.param("id", id)
				.param("tenant", tenant)
				.query((rs, n) -> new Customer(rs.getLong("id"), rs.getString("name"), rs.getString("email"),
						rs.getString("city"), rs.getString("status"), rs.getInt("credit_limit"), rs.getInt("version"),
						toInstant(rs.getTimestamp("updated_at"))))
				.optional();
	}

	private static java.time.Instant toInstant(Timestamp ts) {
		return ts == null ? null : ts.toInstant();
	}
}
