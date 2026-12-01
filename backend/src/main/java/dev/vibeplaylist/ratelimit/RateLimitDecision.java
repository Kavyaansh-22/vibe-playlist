package dev.vibeplaylist.ratelimit;

import java.time.Duration;

/** Result of asking a rate limiter: allowed, or denied with how long to wait. */
public record RateLimitDecision(boolean allowed, Duration retryAfter) {

    static RateLimitDecision allow() {
        return new RateLimitDecision(true, Duration.ZERO);
    }

    static RateLimitDecision deny(Duration retryAfter) {
        return new RateLimitDecision(false, retryAfter);
    }
}
