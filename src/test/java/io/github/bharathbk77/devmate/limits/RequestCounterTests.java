package io.github.bharathbk77.devmate.limits;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RequestCounterTests {

	private final AtomicLong now = new AtomicLong();

	private final RequestCounter counter = new RequestCounter(2, Duration.ofMinutes(1), now::get);

	@Test
	void blocksAtTheLimitAndStartsAgainAfterTheWindow() {
		assertThat(counter.tryAdd("a")).isTrue();
		assertThat(counter.secondsBlocked("a")).isZero();
		assertThat(counter.tryAdd("a")).isTrue();
		assertThat(counter.tryAdd("a")).isFalse();
		assertThat(counter.secondsBlocked("a")).isBetween(60L, 61L);

		now.addAndGet(Duration.ofMinutes(1).toNanos());
		assertThat(counter.tryAdd("a")).isTrue();
	}

	@Test
	void countsEachKeySeparately() {
		counter.tryAdd("a");
		counter.tryAdd("a");
		assertThat(counter.tryAdd("a")).isFalse();
		assertThat(counter.tryAdd("b")).isTrue();
	}

}
