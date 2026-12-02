package dev.vibeplaylist.spotify;

import java.time.Duration;

/** A Spotify request that didn't work, in the few ways we answer differently. */
public class SpotifyException extends RuntimeException {

    public enum Reason { LOGIN_NEEDED, LIMITED_BETA, RATE_LIMITED, NO_SONGS, UNAVAILABLE }

    private final Reason reason;
    private final Duration retryAfter;

    public SpotifyException(Reason reason) {
        this(reason, Duration.ZERO);
    }

    private SpotifyException(Reason reason, Duration retryAfter) {
        super(reason.name());
        this.reason = reason;
        this.retryAfter = retryAfter;
    }

    public static SpotifyException rateLimited(Duration retryAfter) {
        return new SpotifyException(Reason.RATE_LIMITED, retryAfter);
    }

    public Reason getReason() {
        return reason;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
