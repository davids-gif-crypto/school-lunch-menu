package lunchmenu.security;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

/** Counts requests per visitor and starts over every minute, so the counts never pile up. */
class RateLimiter {

    private final int requestsPerMinute;
    private final Clock clock;
    private final Map<String, Integer> counts = new HashMap<>();
    private long currentMinute;

    RateLimiter(int requestsPerMinute, Clock clock) {
        this.requestsPerMinute = requestsPerMinute;
        this.clock = clock;
    }

    synchronized boolean allow(String visitor) {
        long minute = clock.instant().getEpochSecond() / 60;
        if (minute != currentMinute) {
            counts.clear();
            currentMinute = minute;
        }
        return counts.merge(visitor, 1, Integer::sum) <= requestsPerMinute;
    }
}
