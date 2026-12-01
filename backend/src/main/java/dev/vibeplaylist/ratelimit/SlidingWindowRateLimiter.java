package dev.vibeplaylist.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window-log rate limiter: "at most {@code limit} requests in any {@code window}".
 *
 * <p>For each key we keep a queue of the timestamps of its allowed requests, oldest first.
 * On every request:
 * <ol>
 *   <li>Drop timestamps older than (now - window) from the front: they no longer count.</li>
 *   <li>If fewer than {@code limit} remain, record now at the back and allow.</li>
 *   <li>Otherwise deny. The caller can retry when the oldest timestamp leaves the
 *       window: oldest + window - now.</li>
 * </ol>
 *
 * <p>Why a sliding window: a fixed window ("3 per calendar minute") lets someone send 3 at
 * 10:00:59 and 3 more at 10:01:00, 6 in one second. Here any 60-second span holds at most 3.
 *
 * <p>Cost: O(limit) memory per key, and each timestamp is added and removed once, so
 * O(1) amortised time per request.
 *
 * <p>Thread safety: {@link ConcurrentHashMap#compute} runs the update for one key
 * atomically (other threads on the same key wait; different keys don't block each other),
 * so the plain ArrayDeque inside never sees two threads at once.
 */
public class SlidingWindowRateLimiter implements RateLimiter {

    private final int limit;
    private final long windowMillis;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Long>> requestLog = new ConcurrentHashMap<>();

    public SlidingWindowRateLimiter(int limit, Duration window, Clock clock) {
        this.limit = limit;
        this.windowMillis = window.toMillis();
        this.clock = clock;
    }

    @Override
    public RateLimitDecision tryAcquire(String key) {
        long now = clock.millis();
        RateLimitDecision[] decision = new RateLimitDecision[1]; // compute() returns the deque, so pass the result out this way

        requestLog.compute(key, (k, timestamps) -> {
            if (timestamps == null) {
                timestamps = new ArrayDeque<>();
            }
            dropExpired(timestamps, now);
            if (timestamps.size() < limit) {
                timestamps.addLast(now);
                decision[0] = RateLimitDecision.allow();
            } else {
                // Denied requests are NOT recorded, so spamming while blocked doesn't extend the block.
                long oldest = timestamps.peekFirst();
                decision[0] = RateLimitDecision.deny(Duration.ofMillis(oldest + windowMillis - now));
            }
            return timestamps;
        });
        return decision[0];
    }

    /**
     * Forget keys with no requests left in the window, so memory doesn't grow with every IP ever seen.
     * Returning null from computeIfPresent removes the entry atomically.
     */
    public void evictIdle() {
        long now = clock.millis();
        for (String key : requestLog.keySet()) {
            requestLog.computeIfPresent(key, (k, timestamps) -> {
                dropExpired(timestamps, now);
                return timestamps.isEmpty() ? null : timestamps;
            });
        }
    }

    public int trackedKeys() {
        return requestLog.size();
    }

    /** A timestamp exactly one window old has left the window. */
    private void dropExpired(Deque<Long> timestamps, long now) {
        while (!timestamps.isEmpty() && timestamps.peekFirst() <= now - windowMillis) {
            timestamps.pollFirst();
        }
    }
}
