package dev.vibeplaylist.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class SlidingWindowRateLimiterTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-02T10:00:00Z"));

    /** 3 requests per 60 seconds. */
    private final SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(3, Duration.ofSeconds(60), clock);

    @Test
    void allowsUpToTheLimitThenRejects() {
        assertThat(limiter.tryAcquire("ip-1").allowed()).isTrue();
        assertThat(limiter.tryAcquire("ip-1").allowed()).isTrue();
        assertThat(limiter.tryAcquire("ip-1").allowed()).isTrue();
        assertThat(limiter.tryAcquire("ip-1").allowed()).isFalse();
    }

    @Test
    void retryAfterIsWhenTheOldestRequestLeavesTheWindow() {
        limiter.tryAcquire("ip-1");               // t = 0s
        clock.advance(Duration.ofSeconds(10));
        limiter.tryAcquire("ip-1");               // t = 10s
        limiter.tryAcquire("ip-1");               // t = 10s
        clock.advance(Duration.ofSeconds(5));     // t = 15s

        RateLimitDecision denied = limiter.tryAcquire("ip-1");

        assertThat(denied.allowed()).isFalse();
        assertThat(denied.retryAfter()).isEqualTo(Duration.ofSeconds(45)); // oldest (t=0) expires at t=60
    }

    @Test
    void windowSlidesRatherThanResettingAllAtOnce() {
        limiter.tryAcquire("ip-1");               // t = 0s
        clock.advance(Duration.ofSeconds(30));
        limiter.tryAcquire("ip-1");               // t = 30s
        limiter.tryAcquire("ip-1");               // t = 30s
        clock.advance(Duration.ofSeconds(30));    // t = 60s: only the t=0 request has left

        assertThat(limiter.tryAcquire("ip-1").allowed()).as("one slot freed").isTrue();
        assertThat(limiter.tryAcquire("ip-1").allowed()).as("the two t=30 requests still count").isFalse();
    }

    @Test
    void requestOneMillisecondBeforeWindowEndStillCounts() {
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");
        clock.advance(Duration.ofSeconds(60).minusMillis(1));

        RateLimitDecision denied = limiter.tryAcquire("ip-1");
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.retryAfter()).isEqualTo(Duration.ofMillis(1));
    }

    @Test
    void deniedRequestsDoNotUseUpTheWindow() {
        limiter.tryAcquire("ip-1");               // t = 0s, three allowed
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");
        clock.advance(Duration.ofSeconds(30));
        for (int i = 0; i < 10; i++) {
            limiter.tryAcquire("ip-1");           // t = 30s, spamming while blocked
        }
        clock.advance(Duration.ofSeconds(30));    // t = 60s: the t=0 requests have left

        // If denied requests were recorded, the t=30 spam would still fill the window.
        assertThat(limiter.tryAcquire("ip-1").allowed()).isTrue();
    }

    @Test
    void keysAreLimitedIndependently() {
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");
        limiter.tryAcquire("ip-1");

        assertThat(limiter.tryAcquire("ip-2").allowed()).isTrue();
    }

    @Test
    void evictIdleForgetsKeysWithNoRecentRequests() {
        limiter.tryAcquire("ip-1");
        clock.advance(Duration.ofSeconds(61));

        limiter.evictIdle();

        assertThat(limiter.trackedKeys()).isZero();
    }

    @Test
    void underConcurrencyExactlyTheLimitIsAllowed() throws Exception {
        SlidingWindowRateLimiter big = new SlidingWindowRateLimiter(100, Duration.ofSeconds(60), clock);
        AtomicInteger allowed = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(50);

        for (int t = 0; t < 50; t++) {
            pool.submit(() -> {
                start.await();                        // all threads fire at the same moment
                for (int i = 0; i < 10; i++) {        // 50 × 10 = 500 attempts
                    if (big.tryAcquire("same-key").allowed()) allowed.incrementAndGet();
                }
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS)).isTrue();

        assertThat(allowed.get()).isEqualTo(100);
    }
}
