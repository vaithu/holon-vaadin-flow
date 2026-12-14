package com.iyensoft.loadtest.playwright;

import java.util.Locale;

/** How the rows of a data set are spread over users and iterations (the scenario definition's {@code partition}). */
public enum DataPartition {

	/** One row per user, kept for all of that user's iterations. */
	PER_VU,
	/** A new row for every iteration. */
	PER_ITERATION,
	/** One row per user; tenants are rows of the set. */
	PER_TENANT,
	/** Any row; all users may use the same records. */
	SHARED;

	public static DataPartition of(String value) {
		if (value == null || value.isBlank()) {
			return PER_ITERATION;
		}
		return valueOf(value.strip().toUpperCase(Locale.ROOT).replace('-', '_'));
	}

	/** Row index (before wrapping around the set's size). */
	public long index(int userIndex, long iteration) {
		return switch (this) {
			case PER_VU, PER_TENANT -> userIndex;
			case PER_ITERATION, SHARED -> iteration;
		};
	}
}
