package lunchmenu.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import lunchmenu.TestClock;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private final TestClock clock = new TestClock("2030-03-06T17:00:00Z");
    private final RateLimiter limiter = new RateLimiter(2, clock);

    @Test
    void countsEachVisitorSeparately() {
        assertThat(limiter.allow("a")).isTrue();
        assertThat(limiter.allow("a")).isTrue();
        assertThat(limiter.allow("a")).isFalse();
        assertThat(limiter.allow("b")).isTrue();
    }

    @Test
    void startsOverEveryMinute() {
        limiter.allow("a");
        limiter.allow("a");
        clock.advance(Duration.ofMinutes(1));

        assertThat(limiter.allow("a")).isTrue();
    }
}
