package com.iyensoft.loadtest.worker.core;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Measures how hard this load generator works during a run: host (or container) CPU and memory, this process's CPU
 * and heap and, on Linux, network bytes. A generator above the CPU threshold for most of the run (p90), or close to
 * its memory limit, is flagged as saturated: its latencies include its own queueing and its share should be smaller.
 * <p>
 * The JVM reports the CPU and memory of its container when it runs in one; on a host shared with the system under
 * test (a local run) the numbers include that system, so the flag is only meaningful on dedicated generator hosts.
 * </p>
 */
public final class CapacityMonitor implements AutoCloseable {

	/** Memory use above this share of the total marks the generator saturated. */
	static final double MEMORY_SATURATION = 0.90;

	/** One measurement; values that the platform cannot provide are negative. */
	public record Sample(double cpu, double processCpu, long memoryUsed, long memoryTotal, long heapUsed, long rxBytes,
			long txBytes) {

		public double memoryRatio() {
			return memoryTotal <= 0 || memoryUsed < 0 ? -1 : (double) memoryUsed / memoryTotal;
		}
	}

	private final double cpuThreshold;
	private final Path netDev;
	private final List<Sample> samples = new ArrayList<>();
	private final ScheduledExecutorService timer;
	private volatile Sample latest;

	/** Starts sampling every {@code periodMillis}; {@code periodMillis <= 0} samples only on {@link #sample()}. */
	public CapacityMonitor(double cpuThreshold, long periodMillis) {
		this(cpuThreshold, periodMillis, Path.of("/proc/net/dev"));
	}

	CapacityMonitor(double cpuThreshold, long periodMillis, Path netDev) {
		this.cpuThreshold = cpuThreshold;
		this.netDev = netDev;
		if (periodMillis > 0) {
			timer = Executors.newSingleThreadScheduledExecutor(r -> {
				Thread t = new Thread(r, "capacity-monitor");
				t.setDaemon(true);
				return t;
			});
			timer.scheduleAtFixedRate(this::sample, 0, periodMillis, TimeUnit.MILLISECONDS);
		}
		else {
			timer = null;
		}
	}

	/** Takes one measurement and keeps it. */
	public Sample sample() {
		Sample s = measure();
		synchronized (samples) {
			samples.add(s);
		}
		latest = s;
		return s;
	}

	void record(Sample s) {
		synchronized (samples) {
			samples.add(s);
		}
		latest = s;
	}

	public Sample latest() {
		return latest;
	}

	@Override
	public void close() {
		if (timer != null) {
			timer.shutdownNow();
		}
	}

	/** The current sample for heartbeats: {@code {cpu, processCpu, memoryRatio, heapUsedBytes}}. */
	public static ObjectNode current(JsonMapper json, Sample s) {
		ObjectNode out = json.createObjectNode();
		if (s == null) {
			return out;
		}
		putIfKnown(out, "cpu", s.cpu());
		putIfKnown(out, "processCpu", s.processCpu());
		putIfKnown(out, "memoryRatio", s.memoryRatio());
		out.put("heapUsedBytes", s.heapUsed());
		return out;
	}

	/**
	 * The run summary: {@code cpuAvg, cpuP90, cpuMax, memMaxRatio, memMaxBytes, heapMaxBytes, netRxBytes,
	 * netTxBytes, samples, saturated, saturationReasons, recommendedMaxVus}.
	 *
	 * @param assignedVus the VUs (or browser users) this worker ran
	 */
	public ObjectNode summary(JsonMapper json, int assignedVus) {
		List<Sample> all;
		synchronized (samples) {
			all = List.copyOf(samples);
		}
		ObjectNode out = json.createObjectNode().put("samples", all.size()).put("cpuThreshold", cpuThreshold);
		double[] cpu = all.stream().mapToDouble(Sample::cpu).filter(v -> v >= 0).sorted().toArray();
		List<String> reasons = new ArrayList<>();
		if (cpu.length > 0) {
			double p90 = percentile(cpu, 0.90);
			out.put("cpuAvg", round(Arrays.stream(cpu).average().orElse(0))).put("cpuP90", round(p90))
					.put("cpuMax", round(cpu[cpu.length - 1]));
			if (p90 > cpuThreshold) {
				reasons.add(String.format(java.util.Locale.ROOT, "cpu p90 %.0f%% > %.0f%%", p90 * 100,
						cpuThreshold * 100));
			}
			if (assignedVus > 0 && p90 > 0.05) {
				out.put("recommendedMaxVus", (int) Math.floor(assignedVus * cpuThreshold / p90));
			}
		}
		double memMax = all.stream().mapToDouble(Sample::memoryRatio).max().orElse(-1);
		if (memMax >= 0) {
			out.put("memMaxRatio", round(memMax));
			out.put("memMaxBytes", all.stream().mapToLong(Sample::memoryUsed).max().orElse(0));
			if (memMax > MEMORY_SATURATION) {
				reasons.add(String.format(java.util.Locale.ROOT, "memory %.0f%% > %.0f%%", memMax * 100,
						MEMORY_SATURATION * 100));
			}
		}
		out.put("heapMaxBytes", all.stream().mapToLong(Sample::heapUsed).max().orElse(0));
		if (all.size() >= 2 && all.get(0).rxBytes() >= 0 && all.get(all.size() - 1).rxBytes() >= 0) {
			out.put("netRxBytes", all.get(all.size() - 1).rxBytes() - all.get(0).rxBytes())
					.put("netTxBytes", all.get(all.size() - 1).txBytes() - all.get(0).txBytes());
		}
		out.put("saturated", !reasons.isEmpty());
		ArrayNode r = out.putArray("saturationReasons");
		reasons.forEach(r::add);
		return out;
	}

	/** Nearest-rank percentile of sorted values. */
	static double percentile(double[] sorted, double p) {
		int rank = (int) Math.ceil(p * sorted.length);
		return sorted[Math.max(0, Math.min(sorted.length - 1, rank - 1))];
	}

	private Sample measure() {
		double cpu = -1;
		double processCpu = -1;
		long used = -1;
		long total = -1;
		if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
			cpu = os.getCpuLoad();
			processCpu = os.getProcessCpuLoad();
			total = os.getTotalMemorySize();
			used = total - os.getFreeMemorySize();
		}
		long heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
		long[] net = network(netDev);
		return new Sample(cpu, processCpu, used, total, heap, net[0], net[1]);
	}

	/** Received and transmitted bytes of all interfaces except loopback, from a Linux {@code /proc/net/dev}. */
	static long[] network(Path netDev) {
		if (netDev == null || !Files.isReadable(netDev)) {
			return new long[] { -1, -1 };
		}
		try {
			long rx = 0;
			long tx = 0;
			for (String line : Files.readAllLines(netDev)) {
				int colon = line.indexOf(':');
				if (colon < 0) {
					continue;
				}
				String name = line.substring(0, colon).trim();
				String[] f = line.substring(colon + 1).trim().split("\\s+");
				if (name.equals("lo") || f.length < 9) {
					continue;
				}
				rx += Long.parseLong(f[0]);
				tx += Long.parseLong(f[8]);
			}
			return new long[] { rx, tx };
		}
		catch (IOException | NumberFormatException e) {
			return new long[] { -1, -1 };
		}
	}

	private static void putIfKnown(ObjectNode out, String field, double value) {
		if (value >= 0 && Double.isFinite(value)) {
			out.put(field, round(value));
		}
	}

	private static double round(double v) {
		return Math.round(v * 10000) / 10000.0;
	}
}
