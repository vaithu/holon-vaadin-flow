package com.iyensoft.loadtest.sample.crm.data;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iyensoft.loadtest.sample.crm.security.Tenants;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

@Service
public class CustomerService {

	public enum SaveOutcome {
		SAVED, CONFLICT
	}

	private final CustomerRepository repository;
	private final Timer searchTimer;
	private final Timer countTimer;
	private final Timer saveTimer;
	private final Counter saved;
	private final Counter conflicts;

	public CustomerService(CustomerRepository repository, MeterRegistry registry) {
		this.repository = repository;
		this.searchTimer = Timer.builder("crm.customer.search").publishPercentileHistogram().register(registry);
		this.countTimer = Timer.builder("crm.customer.count").publishPercentileHistogram().register(registry);
		this.saveTimer = Timer.builder("crm.customer.save").publishPercentileHistogram().register(registry);
		this.saved = Counter.builder("crm.customer.saves").tag("outcome", "saved").register(registry);
		this.conflicts = Counter.builder("crm.customer.saves").tag("outcome", "conflict").register(registry);
	}

	@Transactional(readOnly = true)
	public List<Customer> find(CustomerFilter filter, int offset, int limit, String sortProperty, boolean asc) {
		return searchTimer.record(() -> repository.find(tenant(), filter, offset, limit, sortProperty, asc));
	}

	@Transactional(readOnly = true)
	public int count(CustomerFilter filter) {
		return countTimer.record(() -> repository.count(tenant(), filter));
	}

	@Transactional
	public SaveOutcome save(Customer original, String name, String email, String status, int creditLimit,
			String username, String sessionId) {
		int tenant = tenant();
		return saveTimer.record(() -> {
			boolean updated = repository.update(tenant, original.id(), original.version(), name, email, status,
					creditLimit, username);
			if (!updated) {
				conflicts.increment();
				return SaveOutcome.CONFLICT;
			}
			repository.insertAudit(tenant, original.id(), username, hash(sessionId), original.creditLimit(), creditLimit);
			saved.increment();
			return SaveOutcome.SAVED;
		});
	}

	/** Every query is scoped to the signed-in user's tenant; there is no unscoped access path. */
	static int tenant() {
		return Tenants.current().id();
	}

	/** Session IDs are credentials; only a truncated hash is persisted for session-independence checks. */
	public static String hash(String sessionId) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(sessionId.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest, 0, 12);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
