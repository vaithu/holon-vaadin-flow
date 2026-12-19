package com.iyensoft.loadtest.controlplane.definition;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.iyensoft.loadtest.controlplane.domain.ConflictException;

/**
 * Splits virtual users across workers in proportion to their capacity, so no single generator saturates first
 * (spec section 9: load generators must not become the bottleneck).
 */
public final class WorkerAllocator {

	public record Capacity(UUID workerId, String name, int maxVus) {
	}

	private WorkerAllocator() {
	}

	/** Returns worker id to assigned VUs, omitting workers that receive none. */
	public static Map<UUID, Integer> allocate(int vus, List<Capacity> workers) {
		if (vus <= 0) {
			throw new IllegalArgumentException("vus must be positive");
		}
		long total = workers.stream().mapToLong(Capacity::maxVus).sum();
		if (total < vus) {
			throw new ConflictException("insufficient worker capacity: %d virtual users requested, %d available "
					+ "across %d healthy worker(s)".formatted(vus, total, workers.size()));
		}
		List<Capacity> ordered = workers.stream()
				.sorted(Comparator.comparingInt(Capacity::maxVus).reversed().thenComparing(Capacity::name))
				.toList();
		Map<UUID, Integer> shares = new LinkedHashMap<>();
		int assigned = 0;
		for (Capacity w : ordered) {
			int share = (int) (vus * (long) w.maxVus() / total);
			shares.put(w.workerId(), share);
			assigned += share;
		}
		// Hand out the rounding remainder one VU at a time, largest workers first, never exceeding capacity.
		while (assigned < vus) {
			for (Capacity w : ordered) {
				if (assigned == vus) {
					break;
				}
				int current = shares.get(w.workerId());
				if (current < w.maxVus()) {
					shares.put(w.workerId(), current + 1);
					assigned++;
				}
			}
		}
		shares.values().removeIf(v -> v == 0);
		return shares;
	}
}
