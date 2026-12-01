package dev.vibeplaylist.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class TokenBucketRateLimiterTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-02T10:00:00Z"));

    /** Bucket holds 3 tokens, refills 1 token every 20 seconds (3 per minute on average). */
    private final TokenBucketRateLimiter limiter =
            new TokenBucketRateLimiter(3, Duration.ofSeconds(20), clock);

    @Test
    void fullBucketAllowsABurstUpToCapacity() {
        assertThat(limiter.tryAcquire("ip-1").allowed()).isTrue();
        assertThat(limiter.tryAcquire("ip-1").allowed()).isTrue();
        assertThat(limiter.tryAcquire("ip-1").allowed()).isTrue();
        assertThat(limiter.tryAcquire("ip-1").allowed()).isFalse();
    }

    @Test
    void emptyBucketSaysHowLongUntilTheNextToken() {
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");
        clock.advance(Duration.ofSeconds(5));

        RateLimitDecision denied = limiter.tryAcquire("ip-1");

        assertThat(denied.allowed()).isFalse();
        assertThat(denied.retryAfter()).isEqualTo(Duration.ofSeconds(15));
    }

    @Test
    void tokensRefillOverTime() {
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");
        clock.advance(Duration.ofSeconds(20));

        assertThat(limiter.tryAcquire("ip-1").allowed()).as("one token back").isTrue();
        assertThat(limiter.tryAcquire("ip-1").allowed()).isFalse();
    }

    @Test
    void bucketNeverHoldsMoreThanCapacity() {
        clock.advance(Duration.ofHours(1)); // would be 180 tokens if uncapped

        for (int i = 0; i < 3; i++) {
            assertThat(limiter.tryAcquire("ip-1").allowed()).isTrue();
        }
        assertThat(limiter.tryAcquire("ip-1").allowed()).isFalse();
    }

    @Test
    void keysHaveSeparateBuckets() {
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");

        assertThat(limiter.tryAcquire("ip-2").allowed()).isTrue();
    }
}
