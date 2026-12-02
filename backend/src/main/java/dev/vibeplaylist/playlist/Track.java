package dev.vibeplaylist.playlist;

import java.nio.charset.StandardCharsets;

import org.springframework.web.util.UriUtils;

import jakarta.persistence.Embeddable;

/** One song. Stored as a row in playlist_track; also what the LLM returns. */
@Embeddable
public record Track(String title, String artist) {

    /** Opens Spotify's own search for this song; needs no login with us. */
    public String spotifySearchUrl() {
        return "https://open.spotify.com/search/" + UriUtils.encode(title + " " + artist, StandardCharsets.UTF_8);
    }
}
