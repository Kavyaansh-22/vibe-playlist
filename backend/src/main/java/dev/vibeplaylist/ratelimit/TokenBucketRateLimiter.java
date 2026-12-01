package dev.vibeplaylist.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token-bucket rate limiter, kept next to the sliding window for comparison.
 *
 * <p>Each key has a bucket holding up to {@code capacity} tokens. A request takes one token;
 * no token means denied. Tokens drip back at one per {@code refillEvery}. Instead of a
 * background timer, we refill lazily: on each request, add the tokens earned since the last one.
 *
 * <p>Sliding window vs token bucket:
 * <ul>
 *   <li>Token bucket: O(1) memory per key (two numbers) and allows short bursts up to
 *       capacity, then a steady rate. Used by AWS API Gateway and Stripe.</li>
 *   <li>Sliding window log: exact ("never more than N in any window") but stores up to N
 *       timestamps per key.</li>
 * </ul>
 */
public class TokenBucketRateLimiter implements RateLimiter {

    private record Bucket(double tokens, long lastRefillMillis) {}

    private final int capacity;
    private final long refillEveryMillis;
    private final Clock clock;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public TokenBucketRateLimiter(int capacity, Duration refillEvery, Clock clock) {
        this.capacity = capacity;
        this.refillEveryMillis = refillEvery.toMillis();
        this.clock = clock;
    }

    @Override
    public RateLimitDecision tryAcquire(String key) {
        long now = clock.millis();
        RateLimitDecision[] decision = new RateLimitDecision[1];

        buckets.compute(key, (k, bucket) -> {
            // New keys start with a full bucket.
            double tokens = bucket == null
                    ? capacity
                    : Math.min(capacity, bucket.tokens() + (double) (now - bucket.lastRefillMillis()) / refillEveryMillis);

            if (tokens >= 1) {
                decision[0] = RateLimitDecision.allow();
                return new Bucket(tokens - 1, now);
            }
            // Time until the fractional token reaches 1.
            long waitMillis = (long) Math.ceil((1 - tokens) * refillEveryMillis);
            decision[0] = RateLimitDecision.deny(Duration.ofMillis(waitMillis));
            return new Bucket(tokens, now);
        });
        return decision[0];
    }
}
