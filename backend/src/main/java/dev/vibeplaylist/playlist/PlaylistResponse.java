package dev.vibeplaylist.playlist;

import java.time.Instant;
import java.util.List;

/** What the API returns. Kept separate from the entity so DB changes don't leak into the API. */
public record PlaylistResponse(
        String slug, String mood, String name, String description, List<Track> tracks,
        PlaylistSource source, Instant createdAt) {

    static PlaylistResponse from(Playlist p) {
        return new PlaylistResponse(
                p.getSlug(), p.getMood(), p.getName(), p.getDescription(), List.copyOf(p.getTracks()),
                p.getSource(), p.getCreatedAt());
    }
}
