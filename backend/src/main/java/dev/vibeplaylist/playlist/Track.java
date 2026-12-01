package dev.vibeplaylist.playlist;

import jakarta.persistence.Embeddable;

/** One song. Stored as a row in playlist_track; also what the LLM returns. */
@Embeddable
public record Track(String title, String artist) {}
