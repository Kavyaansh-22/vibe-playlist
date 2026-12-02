package dev.vibeplaylist.spotify;

import java.time.Instant;

/** The access token proves who is asking (1 hour); the refresh token gets a new one. */
public record SpotifyTokens(String accessToken, String refreshToken, Instant expiresAt) {

    /** Keeps both tokens out of logs. */
    @Override
    public String toString() {
        return "SpotifyTokens[expiresAt=" + expiresAt + "]";
    }
}
