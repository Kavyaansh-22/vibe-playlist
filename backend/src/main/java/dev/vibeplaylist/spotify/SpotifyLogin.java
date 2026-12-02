package dev.vibeplaylist.spotify;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Someone who is logged in. Lives in the server-side session (memory only): the browser holds just
 * a random session ID, and no token is ever written to the database. Restarting the app logs people out.
 */
public class SpotifyLogin {

    /** Session attribute name. */
    public static final String ATTRIBUTE = "spotifyLogin";

    private static final Duration SAFETY = Duration.ofMinutes(1); // an export takes seconds; don't let the token run out midway

    private final long userId;
    private final String displayName;
    private final ReentrantLock refreshing = new ReentrantLock();
    private SpotifyTokens tokens;

    public SpotifyLogin(long userId, String displayName, SpotifyTokens tokens) {
        this.userId = userId;
        this.displayName = displayName;
        this.tokens = tokens;
    }

    public long userId() {
        return userId;
    }

    public String displayName() {
        return displayName;
    }

    /** A token that still works, refreshed if needed. Locked so two tabs don't refresh at once and lose a rotated token. */
    String accessToken(SpotifyClient spotify, Clock clock) {
        refreshing.lock();
        try {
            if (!clock.instant().plus(SAFETY).isBefore(tokens.expiresAt())) {
                tokens = spotify.refresh(tokens.refreshToken());
            }
            return tokens.accessToken();
        } finally {
            refreshing.unlock();
        }
    }
}
