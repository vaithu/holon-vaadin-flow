package com.iyensoft.loadtest.worker.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CapacityMonitorTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();
	private static final long GB = 1L << 30;

	@Test
	void cpuP90AboveTheThresholdIsSaturationAndSuggestsASmallerShare() {
		try (CapacityMonitor m = new CapacityMonitor(0.85, 0, null)) {
			for (int i = 0; i < 10; i++) {
				m.record(new CapacityMonitor.Sample(i < 2 ? 0.5 : 0.95, 0.4, 4 * GB, 8 * GB, 100, -1, -1));
			}
			JsonNode s = m.summary(JSON, 100);
			assertEquals(10, s.path("samples").asInt());
			assertEquals(0.95, s.path("cpuP90").asDouble());
			assertEquals(0.95, s.path("cpuMax").asDouble());
			assertEquals(0.86, s.path("cpuAvg").asDouble(), 1e-9);
			assertTrue(s.path("saturated").asBoolean());
			assertEquals("cpu p90 95% > 85%", s.path("saturationReasons").get(0).asString());
			assertEquals(89, s.path("recommendedMaxVus").asInt());
			assertEquals(0.5, s.path("memMaxRatio").asDouble());
			assertFalse(s.has("netRxBytes"), "no network numbers without /proc/net/dev");
		}
	}

	@Test
	void briefSpikesAreNotSaturationButMemoryPressureIs() {
		try (CapacityMonitor m = new CapacityMonitor(0.85, 0, null)) {
			for (int i = 0; i < 20; i++) {
				m.record(new CapacityMonitor.Sample(i == 0 ? 1.0 : 0.3, 0.2, i == 19 ? (long) (7.6 * GB) : GB, 8 * GB,
						100, 1000 + i, 500 + 2 * i));
			}
			JsonNode s = m.summary(JSON, 50);
			assertEquals(0.3, s.path("cpuP90").asDouble());
			assertTrue(s.path("saturated").asBoolean());
			assertEquals(1, s.path("saturationReasons").size());
			assertTrue(s.path("saturationReasons").get(0).asString().startsWith("memory 95%"));
			assertEquals(19, s.path("netRxBytes").asLong());
			assertEquals(38, s.path("netTxBytes").asLong());
		}
	}

	@Test
	void unknownCpuGivesNoVerdictFromCpu() {
		try (CapacityMonitor m = new CapacityMonitor(0.85, 0, null)) {
			m.record(new CapacityMonitor.Sample(-1, -1, -1, -1, 100, -1, -1));
			JsonNode s = m.summary(JSON, 10);
			assertFalse(s.has("cpuP90"));
			assertFalse(s.path("saturated").asBoolean());
			assertEquals(0, CapacityMonitor.current(JSON, m.latest()).path("cpu").asDouble(0));
			assertFalse(CapacityMonitor.current(JSON, m.latest()).has("cpu"));
		}
	}

	@Test
	void linuxNetworkCountersExcludeLoopback(@TempDir Path tmp) throws Exception {
		Path dev = tmp.resolve("dev");
		Files.writeString(dev, """
				Inter-|   Receive                                                |  Transmit
				 face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
				    lo: 9999      10    0    0    0     0          0         0     9999      10    0    0    0     0       0          0
				  eth0: 1000      10    0    0    0     0          0         0     2000      20    0    0    0     0       0          0
				  eth1:  500       5    0    0    0     0          0         0      700       7    0    0    0     0       0          0
				""");
		assertArrayEquals(new long[] { 1500, 2700 }, CapacityMonitor.network(dev));
		assertArrayEquals(new long[] { -1, -1 }, CapacityMonitor.network(tmp.resolve("missing")));
	}

	@Test
	void realSamplingWorksOnThisPlatform() {
		try (CapacityMonitor m = new CapacityMonitor(0.85, 0)) {
			CapacityMonitor.Sample s = m.sample();
			assertTrue(s.heapUsed() > 0);
			assertTrue(m.summary(JSON, 1).path("samples").asInt() == 1);
		}
	}

	@Test
	void cpuSaturationSettingIsValidated() {
		assertEquals(WorkerSettings.DEFAULT_CPU_SATURATION, WorkerSettings.cpuSaturation(null));
		assertEquals(0.7, WorkerSettings.cpuSaturation(" 0.7 "));
		org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
				() -> WorkerSettings.cpuSaturation("85"));
	}
}
