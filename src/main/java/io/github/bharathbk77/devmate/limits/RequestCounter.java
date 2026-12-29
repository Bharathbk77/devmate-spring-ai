package io.github.bharathbk77.devmate.limits;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Counts events per key and starts again when the time window ends. The counts are kept in
 * memory, so they are lost on a restart and are not shared between servers.
 */
public class RequestCounter {

	/** Keeps memory small when an attacker uses many addresses. The oldest key is dropped. */
	private static final int MAX_KEYS = 10_000;

	private record Window(long startedAt, int count) {
	}

	private final Map<String, Window> windows = new LinkedHashMap<>() {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Window> eldest) {
			return size() > MAX_KEYS;
		}
	};

	private final int limit;

	private final long windowNanos;

	private final LongSupplier clock;

	public RequestCounter(int limit, Duration window) {
		this(limit, window, System::nanoTime);
	}

	RequestCounter(int limit, Duration window, LongSupplier clock) {
		if (limit < 1) {
			throw new IllegalArgumentException("The limit must be at least 1");
		}
		this.limit = limit;
		this.windowNanos = window.toNanos();
		this.clock = clock;
	}

	/** Counts one event, unless the limit is already reached. Returns whether it was counted. */
	public synchronized boolean tryAdd(String key) {
		if (secondsBlocked(key) > 0) {
			return false;
		}
		Window current = windows.get(key);
		windows.put(key, current == null ? new Window(clock.getAsLong(), 1)
				: new Window(current.startedAt(), current.count() + 1));
		return true;
	}

	/** Seconds until the key may continue, or 0 if it is below the limit. */
	public synchronized long secondsBlocked(String key) {
		Window current = windows.get(key);
		if (current == null) {
			return 0;
		}
		long remaining = windowNanos - (clock.getAsLong() - current.startedAt());
		if (remaining <= 0) {
			windows.remove(key);
			return 0;
		}
		return current.count() < limit ? 0 : Duration.ofNanos(remaining).toSeconds() + 1;
	}

}
