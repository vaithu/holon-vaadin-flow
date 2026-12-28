package com.iyensoft.loadtest.instrumentation.evidence;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.LinkedHashMap;
import java.util.Map;

/** Heap, threads, GC totals and uptime of the application JVM. */
public class JvmEvidenceContributor implements EvidenceContributor {

	@Override
	public String name() {
		return "jvm";
	}

	@Override
	public Object evidence() {
		Map<String, Object> jvm = new LinkedHashMap<>();
		MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
		jvm.put("heapUsedBytes", heap.getUsed());
		jvm.put("heapCommittedBytes", heap.getCommitted());
		jvm.put("heapMaxBytes", heap.getMax());
		jvm.put("liveThreads", ManagementFactory.getThreadMXBean().getThreadCount());
		jvm.put("peakThreads", ManagementFactory.getThreadMXBean().getPeakThreadCount());
		long gcCount = 0;
		long gcMillis = 0;
		for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
			gcCount += Math.max(0, gc.getCollectionCount());
			gcMillis += Math.max(0, gc.getCollectionTime());
		}
		jvm.put("gcCollections", gcCount);
		jvm.put("gcTimeMillis", gcMillis);
		jvm.put("availableProcessors", Runtime.getRuntime().availableProcessors());
		jvm.put("uptimeMillis", ManagementFactory.getRuntimeMXBean().getUptime());
		return jvm;
	}
}
