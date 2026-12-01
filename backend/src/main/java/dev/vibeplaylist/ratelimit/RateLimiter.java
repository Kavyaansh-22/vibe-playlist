package dev.vibeplaylist.ratelimit;

/** Decides whether the caller identified by {@code key} (e.g. an IP) may make another request now. */
public interface RateLimiter {

    RateLimitDecision tryAcquire(String key);
}
