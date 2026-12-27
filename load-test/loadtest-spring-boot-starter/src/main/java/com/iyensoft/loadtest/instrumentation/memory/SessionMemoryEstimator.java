package com.iyensoft.loadtest.instrumentation.memory;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.Lock;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import javax.management.Notification;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import com.iyensoft.loadtest.instrumentation.InstrumentationProperties;
import com.iyensoft.loadtest.instrumentation.evidence.EvidenceContributor;
import com.iyensoft.loadtest.instrumentation.memory.SessionSizeEstimator.Estimate;
import com.iyensoft.loadtest.instrumentation.memory.SessionSizeEstimator.TooLargeException;
import com.iyensoft.loadtest.instrumentation.vaadin.VaadinSessionTracker;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.server.VaadinSession;
import com.sun.management.GarbageCollectionNotificationInfo;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Estimates memory per Vaadin session with two independent, clearly approximate methods:
 * <ol>
 * <li><b>Sampled serialized size</b> ({@code vaadin.session.memory.serialized}): every interval a
 * few random live sessions are measured with {@link SessionSizeEstimator} while holding the
 * session lock (acquired with a short timeout; busy sessions are skipped, never waited for).</li>
 * <li><b>Heap per session</b> ({@code vaadin.session.memory.heap.estimate}): heap used after the
 * latest GC minus the post-GC heap observed with no active sessions, divided by active sessions.
 * Includes everything load creates (caches, pools, garbage not yet collected by a young GC), so it
 * is an upper bound that converges as load is steady.</li>
 * </ol>
 */
public class SessionMemoryEstimator implements SmartLifecycle, EvidenceContributor {

	private static final Logger log = LoggerFactory.getLogger(SessionMemoryEstimator.class);

	private final VaadinSessionTracker tracker;
	private final InstrumentationProperties.SessionMemory settings;
	private final Supplier<Set<Object>> sharedObjects;
	private final LongSupplier activeSessions;

	private final DistributionSummary serialized;
	private final DistributionSummary componentCounts;
	private final Map<String, Counter> results = new ConcurrentHashMap<>();
	private final Map<String, LongAdder> resultCounts = new ConcurrentHashMap<>();
	private final MeterRegistry registry;
	private final AtomicLong maxSerialized = new AtomicLong();
	private final AtomicLong maxComponentCount = new AtomicLong();
	private final LongAdder skippedObjects = new LongAdder();
	private volatile double lastIntervalMeanBytes = Double.NaN;

	private final AtomicLong lastPostGcHeap = new AtomicLong(-1);
	private final AtomicLong baselineHeap = new AtomicLong(-1);
	private final List<Runnable> gcListenerRemovals = new ArrayList<>();
	private volatile SessionSizeEstimator estimator;
	private ScheduledExecutorService executor;

	public SessionMemoryEstimator(VaadinSessionTracker tracker, InstrumentationProperties.SessionMemory settings,
			Supplier<Set<Object>> sharedObjects, MeterRegistry registry) {
		this.tracker = tracker;
		this.settings = settings;
		this.sharedObjects = sharedObjects;
		this.activeSessions = tracker::activeSessions;
		this.registry = registry;
		serialized = DistributionSummary.builder("vaadin.session.memory.serialized").baseUnit("bytes")
				.description("Serialized size of sampled Vaadin sessions (estimate of per-session state)")
				.register(registry);
		if (settings.isComponentCountsEnabled()) {
			componentCounts = DistributionSummary.builder("loadtest.vaadin.ui.component.count")
					.baseUnit("components")
					.description("Sampled Vaadin component instances per UI, excluding the UI root")
					.register(registry);
			Gauge.builder("loadtest.vaadin.ui.component.count.max", maxComponentCount, AtomicLong::get)
					.baseUnit("components")
					.description("Largest sampled Vaadin component count for one UI since startup")
					.register(registry);
		} else {
			componentCounts = null;
		}
		Gauge.builder("vaadin.session.memory.heap.estimate", this, SessionMemoryEstimator::heapPerSession)
				.baseUnit("bytes")
				.description("(post-GC heap - idle post-GC heap) / active sessions; upper-bound estimate")
				.register(registry);
	}

	@Override
	public String name() {
		return "sessionMemory";
	}

	/** Bytes of heap per active session, or NaN when not yet known. */
	public double heapPerSession() {
		long sessions = activeSessions.getAsLong();
		long post = lastPostGcHeap.get();
		long base = baselineHeap.get();
		if (sessions <= 0 || post < 0 || base < 0) {
			return Double.NaN;
		}
		return Math.max(0, post - base) / (double) sessions;
	}

	/** Measures up to {@code sampleSize} random live sessions now. Never throws. */
	public void sampleOnce() {
		List<VaadinSession> sessions = new ArrayList<>(tracker.liveSessions());
		if (sessions.isEmpty()) {
			return;
		}
		Collections.shuffle(sessions);
		long total = 0;
		int measured = 0;
		for (VaadinSession session : sessions.subList(0, Math.min(settings.getSampleSize(), sessions.size()))) {
			Long bytes = measure(session);
			if (bytes != null) {
				total += bytes;
				measured++;
			}
		}
		if (measured > 0) {
			lastIntervalMeanBytes = total / (double) measured;
		}
	}

	private Long measure(VaadinSession session) {
		Lock lock = session.getLockInstance();
		if (lock == null) {
			result("closed");
			return null;
		}
		boolean locked;
		try {
			locked = lock.tryLock(settings.getLockTimeout().toMillis(), TimeUnit.MILLISECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
		if (!locked) {
			result("busy");
			return null;
		}
		try {
			List<UI> uis = new ArrayList<>(session.getUIs());
			Estimate estimate = estimator().estimate(uis);
			serialized.record(estimate.bytes());
			maxSerialized.accumulateAndGet(estimate.bytes(), Math::max);
			skippedObjects.add(estimate.skippedObjects());
			if (componentCounts != null) {
				for (UI ui : uis) {
					int count = componentCount(ui);
					componentCounts.record(count);
					maxComponentCount.accumulateAndGet(count, Math::max);
				}
			}
			result("measured");
			return estimate.bytes();
		} catch (TooLargeException e) {
			result("too_large");
			return null;
		} catch (Exception | StackOverflowError e) {
			result("failed");
			log.debug("Session memory measurement failed", e);
			return null;
		} finally {
			lock.unlock();
		}
	}

	private static int componentCount(UI ui) {
		int count = 0;
		Deque<Component> pending = new ArrayDeque<>();
		ui.getChildren().forEach(pending::addLast);
		while (!pending.isEmpty()) {
			Component component = pending.removeLast();
			count++;
			component.getChildren().forEach(pending::addLast);
		}
		return count;
	}

	private SessionSizeEstimator estimator() {
		SessionSizeEstimator e = estimator;
		if (e == null) {
			e = new SessionSizeEstimator(sharedObjects.get(), settings.getExcludedClassPrefixes(),
					settings.getMaxSessionSize().toBytes());
			estimator = e;
		}
		return e;
	}

	private void result(String result) {
		results.computeIfAbsent(result, r -> Counter.builder("vaadin.session.memory.samples").tag("result", r)
				.description("Session memory measurement attempts by result").register(registry)).increment();
		resultCounts.computeIfAbsent(result, r -> new LongAdder()).increment();
	}

	/** Records a post-GC heap size; also updates the idle baseline when no session is active. */
	void recordPostGcHeap(long heapUsed) {
		lastPostGcHeap.set(heapUsed);
		if (activeSessions.getAsLong() == 0) {
			baselineHeap.accumulateAndGet(heapUsed, (old, now) -> old < 0 ? now : Math.min(old, now));
		}
	}

	@Override
	public Object evidence() {
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("method", "estimate: sampled serialized size of each session's UIs and session state "
				+ "(shared/non-serializable objects excluded); heap estimate = (post-GC heap - idle post-GC heap)"
				+ " / active sessions");
		result.put("serializedSamples", serialized.count());
		result.put("serializedMeanBytes", serialized.count() == 0 ? null : Math.round(serialized.mean()));
		result.put("serializedMaxBytes", serialized.count() == 0 ? null : maxSerialized.get());
		if (componentCounts != null) {
			result.put("componentCountSamples", componentCounts.count());
			result.put("componentCountMean", componentCounts.count() == 0 ? null : componentCounts.mean());
			result.put("componentCountMax", componentCounts.count() == 0 ? null : maxComponentCount.get());
		}
		result.put("serializedLastIntervalMeanBytes",
				Double.isNaN(lastIntervalMeanBytes) ? null : Math.round(lastIntervalMeanBytes));
		result.put("excludedObjectsPerSample",
				serialized.count() == 0 ? null : Math.round(skippedObjects.sum() / (double) serialized.count()));
		Map<String, Long> attempts = new LinkedHashMap<>();
		resultCounts.entrySet().stream().sorted(Map.Entry.comparingByKey())
				.forEach(e -> attempts.put(e.getKey(), e.getValue().sum()));
		result.put("attempts", attempts);
		double heap = heapPerSession();
		result.put("heapPerSessionEstimateBytes", Double.isNaN(heap) ? null : Math.round(heap));
		result.put("idlePostGcHeapBytes", baselineHeap.get() < 0 ? null : baselineHeap.get());
		result.put("lastPostGcHeapBytes", lastPostGcHeap.get() < 0 ? null : lastPostGcHeap.get());
		return result;
	}

	@Override
	public synchronized void start() {
		if (executor != null) {
			return;
		}
		installGcListener();
		executor = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "loadtest-session-memory");
			t.setDaemon(true);
			return t;
		});
		long millis = Math.max(1000, settings.getInterval().toMillis());
		executor.scheduleWithFixedDelay(this::sampleOnce, millis, millis, TimeUnit.MILLISECONDS);
	}

	@Override
	public synchronized void stop() {
		if (executor != null) {
			executor.shutdownNow();
			executor = null;
		}
		gcListenerRemovals.forEach(Runnable::run);
		gcListenerRemovals.clear();
	}

	@Override
	public synchronized boolean isRunning() {
		return executor != null;
	}

	private void installGcListener() {
		Set<String> heapPools = new HashSet<>();
		long postGcNow = 0;
		boolean known = false;
		for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
			if (pool.getType() == MemoryType.HEAP) {
				heapPools.add(pool.getName());
				MemoryUsage afterGc = pool.getCollectionUsage();
				if (afterGc != null) {
					postGcNow += afterGc.getUsed();
					known = true;
				}
			}
		}
		// Startup GCs usually happened already: their result is the first idle baseline candidate.
		if (known && postGcNow > 0) {
			recordPostGcHeap(postGcNow);
		}
		NotificationListener listener = (Notification n, Object handback) -> {
			if (!GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(n.getType())) {
				return;
			}
			GarbageCollectionNotificationInfo info = GarbageCollectionNotificationInfo
					.from((CompositeData) n.getUserData());
			long used = 0;
			for (Map.Entry<String, MemoryUsage> e : info.getGcInfo().getMemoryUsageAfterGc().entrySet()) {
				if (heapPools.contains(e.getKey())) {
					used += e.getValue().getUsed();
				}
			}
			recordPostGcHeap(used);
		};
		for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
			if (gc instanceof NotificationEmitter emitter) {
				emitter.addNotificationListener(listener, null, null);
				gcListenerRemovals.add(() -> {
					try {
						emitter.removeNotificationListener(listener);
					} catch (Exception ignored) {
						// already removed
					}
				});
			}
		}
	}
}
