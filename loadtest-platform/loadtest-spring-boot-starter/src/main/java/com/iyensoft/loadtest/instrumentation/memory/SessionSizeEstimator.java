package com.iyensoft.loadtest.instrumentation.memory;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.io.Serializable;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Measures the serialized size of an object graph (typically a {@code VaadinSession}) without
 * storing the bytes. Shared or non-session state is cut out of the graph and written as
 * {@code null}: objects that are not {@link Serializable} (e.g. a service injected into a view),
 * objects in the {@code excluded} identity set (Spring singletons) and objects whose class name
 * starts with an excluded prefix. The result is therefore an estimate of the session's
 * <em>own</em> state, not of the heap it retains: heap size is typically a small multiple of the
 * serialized size.
 */
public final class SessionSizeEstimator {

	/** Result of one measurement. */
	public record Estimate(long bytes, long skippedObjects) {
	}

	/** Thrown when the graph exceeds the configured maximum; measurement stops early. */
	public static final class TooLargeException extends IOException {

		private static final long serialVersionUID = 1L;

		TooLargeException(long max) {
			super("session state exceeds " + max + " bytes");
		}
	}

	private final Set<Object> excluded;
	private final List<String> excludedPrefixes;
	private final long maxBytes;

	/**
	 * @param excluded         identity set of shared objects never counted (may be empty)
	 * @param excludedPrefixes class-name prefixes never counted
	 * @param maxBytes         abort once this many bytes were written
	 */
	public SessionSizeEstimator(Set<Object> excluded, List<String> excludedPrefixes, long maxBytes) {
		Set<Object> identity = Collections.newSetFromMap(new IdentityHashMap<>());
		identity.addAll(excluded);
		this.excluded = identity;
		this.excludedPrefixes = List.copyOf(excludedPrefixes);
		this.maxBytes = maxBytes;
	}

	public Estimate estimate(Object root) throws IOException {
		CountingOutputStream counter = new CountingOutputStream(maxBytes);
		try (BoundaryOutputStream out = new BoundaryOutputStream(counter)) {
			out.writeObject(root);
			out.flush();
			return new Estimate(counter.count, out.skipped);
		}
	}

	private boolean isExcluded(Object obj) {
		if (!(obj instanceof Serializable) || excluded.contains(obj)) {
			return true;
		}
		String name = obj.getClass().getName();
		for (String prefix : excludedPrefixes) {
			if (name.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}

	private final class BoundaryOutputStream extends ObjectOutputStream {

		long skipped;
		private boolean root = true;

		BoundaryOutputStream(OutputStream out) throws IOException {
			super(out);
			enableReplaceObject(true);
		}

		@Override
		protected Object replaceObject(Object obj) {
			if (root) {
				root = false;
				return obj;
			}
			if (obj instanceof String || obj instanceof Enum<?> || obj.getClass().isArray()
					&& obj.getClass().getComponentType().isPrimitive()) {
				return obj;
			}
			if (isExcluded(obj)) {
				skipped++;
				return null;
			}
			return obj;
		}
	}

	private static final class CountingOutputStream extends OutputStream {

		private final long max;
		long count;

		CountingOutputStream(long max) {
			this.max = max;
		}

		@Override
		public void write(int b) throws IOException {
			add(1);
		}

		@Override
		public void write(byte[] b, int off, int len) throws IOException {
			add(len);
		}

		private void add(long n) throws IOException {
			count += n;
			if (count > max) {
				throw new TooLargeException(max);
			}
		}
	}
}
