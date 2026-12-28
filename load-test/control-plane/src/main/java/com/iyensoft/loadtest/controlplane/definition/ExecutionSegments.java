package com.iyensoft.loadtest.controlplane.definition;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * k6 execution segments for workers sharing one engine's load. Every worker runs the same test with
 * {@code --execution-segment} (its slice) and {@code --execution-segment-sequence} (all slices), so k6 splits
 * every scenario consistently and VU and iteration ids stay unique across workers.
 */
public final class ExecutionSegments {

	/** @param segment e.g. {@code 1/3:1}; @param sequence e.g. {@code 0,1/3,1} */
	public record Slice(String segment, String sequence) {
	}

	private ExecutionSegments() {
	}

	/** Slices in the given order, proportional to each share (shares must be positive). */
	public static List<Slice> of(List<Integer> shares) {
		if (shares.isEmpty() || shares.stream().anyMatch(s -> s == null || s <= 0)) {
			throw new IllegalArgumentException("shares must be positive: " + shares);
		}
		int total = shares.stream().mapToInt(Integer::intValue).sum();
		List<String> bounds = new ArrayList<>();
		int cumulative = 0;
		bounds.add(fraction(0, total));
		for (int share : shares) {
			cumulative += share;
			bounds.add(fraction(cumulative, total));
		}
		String sequence = String.join(",", bounds);
		List<Slice> slices = new ArrayList<>();
		for (int i = 0; i < shares.size(); i++) {
			slices.add(new Slice(bounds.get(i) + ":" + bounds.get(i + 1), sequence));
		}
		return slices;
	}

	static String fraction(int numerator, int denominator) {
		if (numerator == 0) {
			return "0";
		}
		if (numerator == denominator) {
			return "1";
		}
		int gcd = BigInteger.valueOf(numerator).gcd(BigInteger.valueOf(denominator)).intValue();
		return numerator / gcd + "/" + denominator / gcd;
	}
}
