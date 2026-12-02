package dev.vibeplaylist.spotify;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bound from spotify.* in application.yml.
 *
 * @param enabled    the off switch for login and export
 * @param afterLogin where the browser goes once a login finished or failed
 */
@ConfigurationProperties(prefix = "spotify")
public record SpotifyProperties(boolean enabled, String clientId, String clientSecret, String redirectUri, String afterLogin) {

    /** Runs whenever one is built, so a missing key stops the app at startup instead of at the first login. */
    public SpotifyProperties {
        if (enabled && clientId.isBlank()) {
            throw new IllegalArgumentException("SPOTIFY_CLIENT_ID is missing but SPOTIFY_ENABLED is true");
        }
        if (enabled && clientSecret.isBlank()) {
            throw new IllegalArgumentException("SPOTIFY_CLIENT_SECRET is missing but SPOTIFY_ENABLED is true");
        }
    }

    /** A record prints every field by default, which could put the secret in a log. */
    @Override
    public String toString() {
        return "SpotifyProperties[enabled=" + enabled + "]";
    }
}
