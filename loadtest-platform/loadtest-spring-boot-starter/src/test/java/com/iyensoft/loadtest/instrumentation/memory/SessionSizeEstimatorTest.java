package com.iyensoft.loadtest.instrumentation.memory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class SessionSizeEstimatorTest {

	static final class NotSerializableService {
		final byte[] big = new byte[1_000_000];
	}

	static final class SharedCache implements Serializable {
		private static final long serialVersionUID = 1L;
		final byte[] big = new byte[1_000_000];
	}

	static final class View implements Serializable {
		private static final long serialVersionUID = 1L;
		final Object service;
		final SharedCache cache;
		final List<String> rows = new ArrayList<>();
		final byte[] own;

		View(Object service, SharedCache cache, int ownBytes) {
			this.service = service;
			this.cache = cache;
			this.own = new byte[ownBytes];
		}
	}

	@Test
	void countsOwnStateAndCutsSharedAndNonSerializableObjects() throws Exception {
		SharedCache shared = new SharedCache();
		SessionSizeEstimator estimator = new SessionSizeEstimator(Set.of(shared), List.of(), 10_000_000);

		SessionSizeEstimator.Estimate small = estimator.estimate(new View(new NotSerializableService(), shared, 1_000));
		SessionSizeEstimator.Estimate large = estimator.estimate(new View(new NotSerializableService(), shared, 50_000));

		assertThat(small.skippedObjects()).isEqualTo(2);
		assertThat(small.bytes()).isBetween(1_000L, 5_000L);
		assertThat(large.bytes() - small.bytes()).isBetween(49_000L, 49_100L);
	}

	@Test
	void excludesByClassNamePrefix() throws Exception {
		SessionSizeEstimator estimator = new SessionSizeEstimator(Set.of(),
				List.of(SharedCache.class.getName()), 10_000_000);
		SessionSizeEstimator.Estimate estimate = estimator.estimate(new View(null, new SharedCache(), 10));
		assertThat(estimate.bytes()).isLessThan(5_000);
		assertThat(estimate.skippedObjects()).isEqualTo(1);
	}

	@Test
	void stopsAtMaximumSize() {
		SessionSizeEstimator estimator = new SessionSizeEstimator(Set.of(), List.of(), 10_000);
		assertThatThrownBy(() -> estimator.estimate(new View(null, null, 100_000)))
				.isInstanceOf(SessionSizeEstimator.TooLargeException.class);
	}
}
