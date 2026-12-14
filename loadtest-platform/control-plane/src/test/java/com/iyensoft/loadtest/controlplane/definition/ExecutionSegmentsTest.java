package com.iyensoft.loadtest.controlplane.definition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

class ExecutionSegmentsTest {

	@Test
	void singleWorkerRunsEverything() {
		assertEquals(List.of(new ExecutionSegments.Slice("0:1", "0,1")), ExecutionSegments.of(List.of(40)));
	}

	@Test
	void slicesAreProportionalAndReduced() {
		List<ExecutionSegments.Slice> slices = ExecutionSegments.of(List.of(30, 20, 50));
		assertEquals("0,3/10,1/2,1", slices.get(0).sequence());
		assertEquals(List.of("0:3/10", "3/10:1/2", "1/2:1"),
				slices.stream().map(ExecutionSegments.Slice::segment).toList());
		slices.forEach(s -> assertEquals("0,3/10,1/2,1", s.sequence()));
	}

	@Test
	void equalSharesGiveThirds() {
		assertEquals(List.of("0:1/3", "1/3:2/3", "2/3:1"),
				ExecutionSegments.of(List.of(7, 7, 7)).stream().map(ExecutionSegments.Slice::segment).toList());
	}

	@Test
	void rejectsEmptyOrNonPositiveShares() {
		assertThrows(IllegalArgumentException.class, () -> ExecutionSegments.of(List.of()));
		assertThrows(IllegalArgumentException.class, () -> ExecutionSegments.of(List.of(10, 0)));
	}
}
